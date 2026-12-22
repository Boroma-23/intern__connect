package com.internconnect.auth;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.AuditService;
import com.internconnect.common.CryptoUtil;
import com.internconnect.config.AppProperties;
import com.internconnect.config.JwtService;
import com.internconnect.notification.NotificationService;
import com.internconnect.profile.*;
import com.internconnect.subscription.Subscription;
import com.internconnect.subscription.SubscriptionPlanRepository;
import com.internconnect.subscription.SubscriptionRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final UserRepository userRepo;
    private final StudentProfileRepository studentRepo;
    private final RecruiterProfileRepository recruiterRepo;
    private final CompanyRepository companyRepo;
    private final SessionRepository sessionRepo;
    private final LoginHistoryRepository historyRepo;
    private final SubscriptionPlanRepository planRepo;
    private final SubscriptionRepository subRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OtpService otpService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AppProperties props;

    public AuthController(UserRepository userRepo, StudentProfileRepository studentRepo,
                          RecruiterProfileRepository recruiterRepo, CompanyRepository companyRepo,
                          SessionRepository sessionRepo, LoginHistoryRepository historyRepo,
                          SubscriptionPlanRepository planRepo, SubscriptionRepository subRepo,
                          PasswordEncoder passwordEncoder, JwtService jwtService, OtpService otpService,
                          AuditService audit, NotificationService notifications, AppProperties props) {
        this.userRepo = userRepo;
        this.studentRepo = studentRepo;
        this.recruiterRepo = recruiterRepo;
        this.companyRepo = companyRepo;
        this.sessionRepo = sessionRepo;
        this.historyRepo = historyRepo;
        this.planRepo = planRepo;
        this.subRepo = subRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.otpService = otpService;
        this.audit = audit;
        this.notifications = notifications;
        this.props = props;
    }

    public record RegisterReq(
            @NotBlank String role,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email String email,
            String phone,
            @NotBlank @Size(min = 8, max = 100) String password,
            String companyName
    ) {}

    public record LoginReq(@NotBlank @Email String email, @NotBlank String password) {}
    public record VerifyOtpLoginReq(@NotBlank String challengeId, @NotBlank String otp) {}
    public record RefreshReq(@NotBlank String refreshToken) {}
    public record RecoveryRequest(@NotBlank String identifier) {}
    public record RecoveryReset(@NotBlank String identifier, @NotBlank String otp, @NotBlank @Size(min = 8) String newPassword) {}

    @PostMapping("/register")
    @Transactional
    public ApiResponse<Map<String, Object>> register(@Valid @RequestBody RegisterReq req, HttpServletRequest http) {
        String email = req.email().trim().toLowerCase();
        if (userRepo.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        if (req.phone() != null && !req.phone().isBlank() && userRepo.existsByPhone(req.phone().trim())) {
            throw ApiException.conflict("An account with this phone number already exists.");
        }
        User.Role role;
        try {
            role = User.Role.valueOf(req.role().trim().toUpperCase());
        } catch (Exception e) {
            throw ApiException.badRequest("Invalid account role.");
        }
        if (role == User.Role.ADMIN) {
            throw ApiException.forbidden("Admin accounts cannot be self-registered.");
        }
        if (!req.password().matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$")) {
            throw ApiException.badRequest("Password must contain uppercase, lowercase, and numeric characters (min 8 chars).");
        }

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPhone(req.phone() == null || req.phone().isBlank() ? null : req.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(role);
        user = userRepo.save(user);

        if (role == User.Role.STUDENT) {
            StudentProfile sp = new StudentProfile();
            sp.setUserId(user.getId());
            studentRepo.save(sp);
            final Long uid = user.getId();
            planRepo.findByCodeIgnoreCase("FREE").ifPresent(free -> {
                Subscription s = new Subscription();
                s.setUserId(uid);
                s.setPlanId(free.getId());
                s.setStatus("ACTIVE");
                s.setStartsAt(Instant.now());
                subRepo.save(s);
            });
        } else {
            if (req.companyName() == null || req.companyName().isBlank()) {
                throw ApiException.badRequest("Company name is required for recruiter registration.");
            }
            Company c = new Company();
            c.setName(req.companyName().trim());
            c = companyRepo.save(c);
            RecruiterProfile rp = new RecruiterProfile();
            rp.setUserId(user.getId());
            rp.setCompanyId(c.getId());
            recruiterRepo.save(rp);
        }

        notifications.notifyAndEmail(user.getId(), user.getEmail(), "SECURITY", "Welcome to InternConnect",
                "Your " + role.name().toLowerCase() + " account has been created successfully.");
        audit.record(user.getId(), user.getEmail(), "USER_REGISTERED", "USER", String.valueOf(user.getId()),
                http.getRemoteAddr(), "Role=" + role);

        return ApiResponse.ok("Account created.", issueSession(user, http));
    }

    @PostMapping("/login")
    @Transactional
    public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginReq req, HttpServletRequest http) {
        String email = req.email().trim().toLowerCase();
        String ua = http.getHeader("User-Agent") == null ? "" : http.getHeader("User-Agent");
        String ip = http.getRemoteAddr();
        boolean isMobile = isMobileAgent(ua);
        String browser = detectBrowser(ua);

        User user = userRepo.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            logLogin(user != null ? user.getId() : null, email, ip, isMobile ? "MOBILE" : "DESKTOP", browser, ua, false, true, "Invalid credentials");
            throw ApiException.unauthorized("Invalid email or password.");
        }
        if (user.isSuspended()) {
            logLogin(user.getId(), email, ip, isMobile ? "MOBILE" : "DESKTOP", browser, ua, false, false, "Suspended account");
            throw ApiException.forbidden("Your account is suspended. Please contact support.");
        }

        // Enforce mobile login window (10:00 AM - 1:00 PM Asia/Kolkata) strictly on server
        if (isMobile && props.getSecurity().isMobileWindowEnforced()) {
            ZonedDateTime ist = ZonedDateTime.now(ZoneId.of(props.getSecurity().getMobileWindowZone()));
            int hour = ist.getHour();
            if (hour < props.getSecurity().getMobileWindowStartHour() || hour >= props.getSecurity().getMobileWindowEndHour()) {
                logLogin(user.getId(), email, ip, "MOBILE", browser, ua, false, false, "Outside 10 AM–1 PM IST mobile window");
                throw ApiException.forbidden("Mobile login is only permitted between 10:00 AM and 1:00 PM IST.");
            }
        }

        // Chrome login signal -> email OTP challenge (risk signal, never sole proof of identity)
        if ("Chrome".equals(browser) && props.getSecurity().isChromeOtpEnabled()) {
            OtpVerification ov = otpService.issueOtp(user.getId(), user.getEmail(), "CHROME_LOGIN", false, "InternConnect Chrome Login Verification");
            audit.record(user.getId(), user.getEmail(), "CHROME_OTP_ISSUED", "USER", String.valueOf(user.getId()), ip, "User-Agent signal triggered OTP");
            Map<String, Object> challenge = new LinkedHashMap<>();
            challenge.put("otpRequired", true);
            challenge.put("challengeId", ov.getChallengeId());
            challenge.put("message", "Email OTP verification is required to complete this Chrome sign-in.");
            return ApiResponse.ok("OTP verification required.", challenge);
        }

        logLogin(user.getId(), email, ip, isMobile ? "MOBILE" : "DESKTOP", browser, ua, true, false, null);
        return ApiResponse.ok("Signed in.", issueSession(user, http));
    }

    @PostMapping("/login/verify-otp")
    @Transactional
    public ApiResponse<Map<String, Object>> verifyOtpLogin(@Valid @RequestBody VerifyOtpLoginReq req, HttpServletRequest http) {
        OtpVerification ov = otpService.verifyByChallenge(req.challengeId(), req.otp());
        if (!"CHROME_LOGIN".equals(ov.getPurpose())) {
            throw ApiException.badRequest("Invalid verification challenge purpose.");
        }
        User user = userRepo.findById(ov.getUserId()).orElseThrow(() -> ApiException.unauthorized("User not found."));
        if (user.isSuspended()) throw ApiException.forbidden("Your account is suspended. Please contact support.");
        String ua = http.getHeader("User-Agent") == null ? "" : http.getHeader("User-Agent");
        logLogin(user.getId(), user.getEmail(), http.getRemoteAddr(), isMobileAgent(ua) ? "MOBILE" : "DESKTOP", detectBrowser(ua), ua, true, false, "Verified via email OTP");
        audit.record(user.getId(), user.getEmail(), "CHROME_OTP_VERIFIED", "USER", String.valueOf(user.getId()), http.getRemoteAddr(), "Login completed");
        return ApiResponse.ok("Signed in.", issueSession(user, http));
    }

    @PostMapping("/refresh")
    @Transactional
    public ApiResponse<Map<String, Object>> refresh(@Valid @RequestBody RefreshReq req, HttpServletRequest http) {
        String hash = CryptoUtil.sha256Hex(req.refreshToken());
        Session old = sessionRepo.findLockedByRefreshTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token."));
        if (old.isRevoked() || !Instant.now().isBefore(old.getExpiresAt())) {
            throw ApiException.unauthorized("Refresh token expired or revoked.");
        }
        User user = userRepo.findById(old.getUserId()).orElseThrow(() -> ApiException.unauthorized("Account unavailable."));
        if (user.isSuspended()) throw ApiException.forbidden("Account suspended.");

        // Rotate refresh token
        String newRefresh = CryptoUtil.generateSecureToken(48);
        old.setRefreshTokenHash(CryptoUtil.sha256Hex(newRefresh));
        old.setLastSeenAt(Instant.now());
        old.setExpiresAt(Instant.now().plus(props.getJwt().getRefreshTtlDays(), ChronoUnit.DAYS));
        sessionRepo.save(old);

        String accessToken = jwtService.createAccessToken(user, old.getId());
        return ApiResponse.ok(buildAuthPayload(user, accessToken, newRefresh));
    }

    @PostMapping("/logout")
    @Transactional
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                Long sid = jwtService.parse(authHeader.substring(7)).get("sid", Long.class);
                if (sid != null) {
                    sessionRepo.findById(sid).ifPresent(s -> { s.setRevoked(true); sessionRepo.save(s); });
                }
            } catch (Exception ignored) {}
        }
        return ApiResponse.ok("Logged out.", null);
    }

    @PostMapping("/recovery/request")
    @Transactional
    public ApiResponse<Void> requestRecovery(@Valid @RequestBody RecoveryRequest req, HttpServletRequest http) {
        String id = req.identifier().trim();
        User user = id.contains("@")
                ? userRepo.findByEmailIgnoreCase(id).orElse(null)
                : userRepo.findByPhone(id).orElse(null);

        // Non-enumerating response: do not reveal whether account exists
        if (user != null) {
            otpService.issueOtp(user.getId(), id, "PASSWORD_RECOVERY", true, "InternConnect Password Recovery Code");
            audit.record(user.getId(), user.getEmail(), "RECOVERY_REQUESTED", "USER", String.valueOf(user.getId()),
                    http.getRemoteAddr(), "24h cooldown enforced");
        }
        return ApiResponse.ok("If an eligible account exists, a recovery OTP has been dispatched.", null);
    }

    @PostMapping("/recovery/reset")
    @Transactional
    public ApiResponse<Void> resetPassword(@Valid @RequestBody RecoveryReset req, HttpServletRequest http) {
        OtpVerification ov = otpService.verifyLatest(req.identifier(), "PASSWORD_RECOVERY", req.otp());
        User user = userRepo.findById(ov.getUserId()).orElseThrow(() -> ApiException.badRequest("Recovery request invalid."));
        if (!req.newPassword().matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$")) {
            throw ApiException.badRequest("Password must contain uppercase, lowercase, and numeric characters (min 8 chars).");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepo.save(user);
        // Revoke all existing sessions on password reset
        sessionRepo.findByUserIdOrderByCreatedAtDesc(user.getId()).forEach(s -> { s.setRevoked(true); sessionRepo.save(s); });
        notifications.notifyAndEmail(user.getId(), user.getEmail(), "SECURITY", "Password Changed",
                "Your password was reset via account recovery and all active sessions were revoked.");
        audit.record(user.getId(), user.getEmail(), "PASSWORD_RESET", "USER", String.valueOf(user.getId()),
                http.getRemoteAddr(), "Sessions revoked");
        return ApiResponse.ok("Password reset successful.", null);
    }

    private Map<String, Object> issueSession(User user, HttpServletRequest http) {
        String ua = http.getHeader("User-Agent") == null ? "" : http.getHeader("User-Agent");
        String refresh = CryptoUtil.generateSecureToken(48);
        Session s = new Session();
        s.setUserId(user.getId());
        s.setRefreshTokenHash(CryptoUtil.sha256Hex(refresh));
        s.setDeviceType(isMobileAgent(ua) ? "MOBILE" : "DESKTOP");
        s.setUserAgent(ua.length() > 490 ? ua.substring(0, 490) : ua);
        s.setIpAddress(http.getRemoteAddr());
        s.setExpiresAt(Instant.now().plus(props.getJwt().getRefreshTtlDays(), ChronoUnit.DAYS));
        s = sessionRepo.save(s);
        String access = jwtService.createAccessToken(user, s.getId());
        return buildAuthPayload(user, access, refresh);
    }

    private Map<String, Object> buildAuthPayload(User user, String access, String refresh) {
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("id", user.getId());
        u.put("fullName", user.getFullName());
        u.put("email", user.getEmail());
        u.put("role", user.getRole().name());
        u.put("preferredLanguage", user.getPreferredLanguage());
        u.put("frenchVerified", user.isFrenchVerified());
        u.put("emailVerified", user.isEmailVerified());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("accessToken", access);
        out.put("refreshToken", refresh);
        out.put("user", u);
        return out;
    }

    private void logLogin(Long uid, String email, String ip, String dev, String browser, String ua, boolean ok, boolean susp, String reason) {
        LoginHistory h = new LoginHistory();
        h.setUserId(uid);
        h.setEmailAttempted(email);
        h.setIpAddress(ip);
        h.setDeviceType(dev);
        h.setBrowser(browser);
        h.setUserAgent(ua.length() > 490 ? ua.substring(0, 490) : ua);
        h.setSuccess(ok);
        h.setSuspicious(susp);
        h.setReason(reason);
        historyRepo.save(h);
    }

    static boolean isMobileAgent(String ua) {
        String l = ua.toLowerCase();
        return l.contains("android") || l.contains("iphone") || l.contains("ipad") || l.contains("mobile");
    }

    static String detectBrowser(String ua) {
        String l = ua.toLowerCase();
        if (l.contains("edg/")) return "Edge";
        if (l.contains("opr/") || l.contains("opera")) return "Opera";
        if (l.contains("firefox/")) return "Firefox";
        if (l.contains("chrome/") || l.contains("crios/")) return "Chrome";
        if (l.contains("safari/")) return "Safari";
        return "Other";
    }
}
