package com.internconnect.auth;

import com.internconnect.common.ApiException;
import com.internconnect.common.CryptoUtil;
import com.internconnect.config.AppProperties;
import com.internconnect.email.EmailService;
import com.internconnect.email.EmailTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;

/**
 * Reusable OTP service. Codes are generated with SecureRandom, stored only as a peppered HMAC-SHA256,
 * are single-use, expire, and are subject to resend cooldowns, hourly limits and attempt limits.
 * The plaintext code is only ever placed in the outgoing email; it is never logged or returned.
 */
@Service
public class OtpService {
    public static final Set<String> PURPOSES = Set.of(
            "EMAIL_VERIFICATION", "CHROME_LOGIN", "LOGIN", "PASSWORD_RECOVERY", "PASSWORD_RESET",
            "RESUME_EXPORT", "FRENCH_LANGUAGE", "SENSITIVE_ACTION");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpVerificationRepository repo;
    private final EmailService emailService;
    private final AppProperties props;

    public OtpService(OtpVerificationRepository repo, EmailService emailService, AppProperties props) {
        this.repo = repo;
        this.emailService = emailService;
        this.props = props;
    }

    @Transactional
    public OtpVerification issueOtp(Long userId, String target, String purpose, boolean enforceDailyCooldown, String emailSubject) {
        if (!PURPOSES.contains(purpose)) throw new IllegalArgumentException("Unknown OTP purpose: " + purpose);
        AppProperties.Security cfg = props.getSecurity();
        String normalized = normalize(target);
        Instant now = Instant.now();

        if (enforceDailyCooldown) {
            Instant windowStart = now.minus(cfg.getRecoveryCooldownHours(), ChronoUnit.HOURS);
            if (repo.countByTargetAndPurposeAndCreatedAtAfter(normalized, purpose, windowStart) > 0) {
                throw ApiException.tooManyRequests("Only 1 recovery request is allowed per "
                        + cfg.getRecoveryCooldownHours() + " hours.");
            }
        } else {
            repo.findTopByTargetAndPurposeOrderByCreatedAtDesc(normalized, purpose).ifPresent(prev -> {
                long elapsed = Duration.between(prev.getCreatedAt(), now).getSeconds();
                int cooldown = cfg.getOtpResendCooldownSeconds();
                if (elapsed < cooldown) {
                    throw ApiException.tooManyRequests("Please wait " + (cooldown - elapsed) + " seconds before requesting another OTP.");
                }
            });
        }

        Instant hourAgo = now.minus(1, ChronoUnit.HOURS);
        if (repo.countByTargetAndPurposeAndCreatedAtAfter(normalized, purpose, hourAgo) >= cfg.getOtpMaxPerHour()) {
            throw ApiException.tooManyRequests("Too many verification codes requested. Please try again later.");
        }
        if (userId != null && repo.countByUserIdAndCreatedAtAfter(userId, hourAgo) >= cfg.getOtpMaxPerHourPerAccount()) {
            throw ApiException.tooManyRequests("Too many verification codes requested for this account. Please try again later.");
        }

        // Only the newest code for a target+purpose may be used.
        repo.invalidateActive(normalized, purpose, now);

        String code = generateCode(cfg.getOtpLength());
        OtpVerification ov = new OtpVerification();
        ov.setUserId(userId);
        ov.setTarget(normalized);
        ov.setPurpose(purpose);
        ov.setCodeHash(hashCode(ov.getTarget(), purpose, code));
        ov.setChallengeId(CryptoUtil.generateSecureToken(24));
        ov.setMaxAttempts(cfg.getOtpMaxAttempts());
        ov.setExpiresAt(now.plus(cfg.getOtpTtlMinutes(), ChronoUnit.MINUTES));
        OtpVerification saved = repo.save(ov);

        if (normalized.contains("@")) {
            EmailTemplate template = purpose.startsWith("PASSWORD_") ? EmailTemplate.PASSWORD_RECOVERY
                    : "EMAIL_VERIFICATION".equals(purpose) ? EmailTemplate.EMAIL_VERIFICATION : EmailTemplate.OTP_CODE;
            var result = emailService.send(template, normalized, emailSubject, Map.of(
                    "code", code,
                    "ttlMinutes", String.valueOf(cfg.getOtpTtlMinutes()),
                    "purpose", humanPurpose(purpose)));
            if (!result.delivered() && !(result.skipped() && props.getMail().isAllowUnsentOtp())) {
                // Rolls back the OTP row so the user is not locked out by a cooldown for a code they never got.
                throw new ApiException(HttpStatus.BAD_GATEWAY, "EMAIL_DELIVERY_FAILED",
                        "We could not send the verification email. Please try again shortly.");
            }
        }
        return saved;
    }

    // Failed attempts must commit; otherwise the exception rolls back the counter and permits unlimited guesses.
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public OtpVerification verifyByChallenge(String challengeId, String code) {
        OtpVerification ov = repo.findLockedByChallengeId(challengeId)
                .orElseThrow(() -> ApiException.unauthorized("Invalid or expired verification challenge."));
        validateAndConsume(ov, code);
        return ov;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public OtpVerification verifyLatest(String target, String purpose, String code) {
        OtpVerification ov = repo.findLatestLocked(normalize(target), purpose)
                .orElseThrow(() -> ApiException.badRequest("No active OTP found. Please request a new code."));
        validateAndConsume(ov, code);
        return ov;
    }

    void validateAndConsume(OtpVerification ov, String code) {
        Instant now = Instant.now();
        if (ov.isUsed()) throw ApiException.badRequest("This OTP is no longer valid. Please request a new code.");
        if (now.isAfter(ov.getExpiresAt())) throw ApiException.badRequest("This OTP has expired. Please request a new code.");
        if (ov.getAttempts() >= ov.getMaxAttempts()) {
            ov.setUsed(true);
            ov.setInvalidatedAt(now);
            repo.save(ov);
            throw ApiException.tooManyRequests("Maximum OTP attempts exceeded. Please request a new code.");
        }

        ov.setAttempts(ov.getAttempts() + 1);
        String provided = code == null ? "" : code.trim();
        if (!provided.matches("\\d{4,10}")
                || !CryptoUtil.constantTimeEquals(ov.getCodeHash(), hashCode(ov.getTarget(), ov.getPurpose(), provided))) {
            if (ov.getAttempts() >= ov.getMaxAttempts()) {
                ov.setUsed(true);
                ov.setInvalidatedAt(now);
            }
            repo.save(ov);
            throw ApiException.unauthorized("Invalid OTP code.");
        }
        ov.setUsed(true);
        ov.setConsumedAt(now);
        repo.save(ov);
    }

    String hashCode(String target, String purpose, String code) {
        return CryptoUtil.hmacSha256Hex(pepper(), target + "|" + purpose + "|" + code);
    }

    static String generateCode(int length) {
        int len = Math.max(4, Math.min(10, length));
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(RANDOM.nextInt(10));
        return sb.toString();
    }

    private String pepper() {
        String p = props.getSecurity().getOtpPepper();
        if (p == null || p.isBlank()) p = props.getJwt().getSecret();
        if (p == null || p.isBlank()) throw new IllegalStateException("OTP_PEPPER or JWT_SECRET must be configured.");
        return p;
    }

    private static String normalize(String target) {
        return target == null ? "" : target.trim().toLowerCase();
    }

    private static String humanPurpose(String purpose) {
        return switch (purpose) {
            case "EMAIL_VERIFICATION" -> "verify your email address";
            case "CHROME_LOGIN", "LOGIN" -> "sign in to your account";
            case "PASSWORD_RECOVERY", "PASSWORD_RESET" -> "reset your password";
            case "RESUME_EXPORT" -> "export your resume as PDF";
            case "FRENCH_LANGUAGE" -> "enable French language support";
            default -> "confirm a sensitive account action";
        };
    }
}
