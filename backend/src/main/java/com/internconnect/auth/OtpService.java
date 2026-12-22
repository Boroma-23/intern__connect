package com.internconnect.auth;

import com.internconnect.common.ApiException;
import com.internconnect.common.CryptoUtil;
import com.internconnect.common.MailService;
import com.internconnect.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class OtpService {
    private final OtpVerificationRepository repo;
    private final MailService mailService;
    private final AppProperties props;

    public OtpService(OtpVerificationRepository repo, MailService mailService, AppProperties props) {
        this.repo = repo;
        this.mailService = mailService;
        this.props = props;
    }

    @Transactional
    public OtpVerification issueOtp(Long userId, String target, String purpose, boolean enforceDailyCooldown, String emailSubject) {
        String normalized = target.trim().toLowerCase();
        Instant now = Instant.now();

        if (enforceDailyCooldown) {
            Instant dayAgo = now.minus(props.getSecurity().getRecoveryCooldownHours(), ChronoUnit.HOURS);
            if (repo.countByTargetAndPurposeAndCreatedAtAfter(normalized, purpose, dayAgo) > 0) {
                throw ApiException.tooManyRequests("Only 1 recovery request is allowed per 24 hours.");
            }
        } else {
            repo.findTopByTargetAndPurposeOrderByCreatedAtDesc(normalized, purpose).ifPresent(prev -> {
                long elapsed = Duration.between(prev.getCreatedAt(), now).getSeconds();
                int cooldown = props.getSecurity().getOtpResendCooldownSeconds();
                if (elapsed < cooldown) {
                    throw ApiException.tooManyRequests("Please wait " + (cooldown - elapsed) + " seconds before requesting another OTP.");
                }
            });
        }

        String code = CryptoUtil.generateOtp6();
        OtpVerification ov = new OtpVerification();
        ov.setUserId(userId);
        ov.setTarget(normalized);
        ov.setPurpose(purpose);
        ov.setCodeHash(CryptoUtil.sha256Hex(code));
        ov.setChallengeId(CryptoUtil.generateSecureToken(24));
        ov.setMaxAttempts(props.getSecurity().getOtpMaxAttempts());
        ov.setExpiresAt(now.plus(props.getSecurity().getOtpTtlMinutes(), ChronoUnit.MINUTES));
        OtpVerification saved = repo.save(ov);

        String body = "Your InternConnect verification code is: " + code
                + "\nThis code expires in " + props.getSecurity().getOtpTtlMinutes() + " minutes."
                + "\nIf you did not request this, please secure your account immediately.";
        if (normalized.contains("@")) {
            mailService.sendEmail(normalized, emailSubject, body);
        }
        return saved;
    }

    // Failed attempts must commit; otherwise the exception rolls back the counter and permits unlimited guesses.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public OtpVerification verifyByChallenge(String challengeId, String code) {
        OtpVerification ov = repo.findLockedByChallengeId(challengeId)
                .orElseThrow(() -> ApiException.unauthorized("Invalid or expired verification challenge."));
        validateAndConsume(ov, code);
        return ov;
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public OtpVerification verifyLatest(String target, String purpose, String code) {
        String normalized = target.trim().toLowerCase();
        OtpVerification ov = repo.findLatestLocked(normalized, purpose)
                .orElseThrow(() -> ApiException.badRequest("No active OTP found. Please request a new code."));
        validateAndConsume(ov, code);
        return ov;
    }

    private void validateAndConsume(OtpVerification ov, String code) {
        if (ov.isUsed()) throw ApiException.badRequest("This OTP has already been used.");
        if (Instant.now().isAfter(ov.getExpiresAt())) throw ApiException.badRequest("This OTP has expired. Please request a new code.");
        if (ov.getAttempts() >= ov.getMaxAttempts()) throw ApiException.tooManyRequests("Maximum OTP attempts exceeded.");

        ov.setAttempts(ov.getAttempts() + 1);
        String providedHash = CryptoUtil.sha256Hex(code == null ? "" : code.trim());
        if (!CryptoUtil.constantTimeEquals(ov.getCodeHash(), providedHash)) {
            repo.save(ov);
            throw ApiException.unauthorized("Invalid OTP code.");
        }
        ov.setUsed(true);
        repo.save(ov);
    }
}
