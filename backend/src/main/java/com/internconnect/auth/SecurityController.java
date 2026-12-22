package com.internconnect.auth;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.AuditService;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/security")
public class SecurityController {
    private final LoginHistoryRepository historyRepo;
    private final SessionRepository sessionRepo;
    private final TrustedDeviceRepository deviceRepo;
    private final AuditService audit;
    private final UserRepository userRepo;
    private final OtpService otpService;

    public SecurityController(LoginHistoryRepository historyRepo, SessionRepository sessionRepo,
                              TrustedDeviceRepository deviceRepo, AuditService audit,
                              UserRepository userRepo, OtpService otpService) {
        this.historyRepo = historyRepo;
        this.sessionRepo = sessionRepo;
        this.deviceRepo = deviceRepo;
        this.audit = audit;
        this.userRepo = userRepo;
        this.otpService = otpService;
    }

    public record EmailOtpReq(String otp) {}

    @PostMapping("/email-verification/request-otp")
    @Transactional
    public ApiResponse<Void> requestEmailVerification(@AuthenticationPrincipal AuthPrincipal p, HttpServletRequest req) {
        User user = userRepo.findById(p.userId()).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (user.isEmailVerified()) return ApiResponse.ok("Email is already verified.", null);
        otpService.issueOtp(user.getId(), user.getEmail(), "EMAIL_VERIFICATION", false,
                "InternConnect Email Verification");
        audit.record(user.getId(), user.getEmail(), "EMAIL_VERIFICATION_REQUESTED", "USER",
                String.valueOf(user.getId()), req.getRemoteAddr(), "Email verification OTP requested");
        return ApiResponse.ok("Verification code sent to your registered email.", null);
    }

    @PostMapping("/email-verification/verify")
    @Transactional
    public ApiResponse<java.util.Map<String, Object>> verifyEmail(@AuthenticationPrincipal AuthPrincipal p,
                                                                  @org.springframework.web.bind.annotation.RequestBody EmailOtpReq body,
                                                                  HttpServletRequest req) {
        if (body == null || body.otp() == null || body.otp().isBlank()) {
            throw ApiException.badRequest("Enter the email verification code.");
        }
        User user = userRepo.findById(p.userId()).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (!user.isEmailVerified()) {
            otpService.verifyLatest(user.getEmail(), "EMAIL_VERIFICATION", body.otp());
            user.setEmailVerified(true);
            userRepo.save(user);
            audit.record(user.getId(), user.getEmail(), "EMAIL_VERIFIED", "USER",
                    String.valueOf(user.getId()), req.getRemoteAddr(), "Email address verified");
        }
        return ApiResponse.ok("Email verified.", java.util.Map.of("emailVerified", true));
    }

    @GetMapping("/login-history")
    public ApiResponse<List<LoginHistory>> loginHistory(@AuthenticationPrincipal AuthPrincipal p) {
        return ApiResponse.ok(historyRepo.findTop50ByUserIdOrderByCreatedAtDesc(p.userId()));
    }

    @GetMapping("/sessions")
    public ApiResponse<List<java.util.Map<String, Object>>> sessions(@AuthenticationPrincipal AuthPrincipal p) {
        List<java.util.Map<String, Object>> safe = sessionRepo.findByUserIdOrderByCreatedAtDesc(p.userId()).stream().map(s -> {
            java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("deviceType", s.getDeviceType());
            row.put("userAgent", s.getUserAgent());
            row.put("ipAddress", s.getIpAddress());
            row.put("revoked", s.isRevoked());
            row.put("expiresAt", s.getExpiresAt());
            row.put("lastSeenAt", s.getLastSeenAt());
            row.put("createdAt", s.getCreatedAt());
            row.put("current", s.getId().equals(p.sessionId()));
            return row;
        }).toList();
        return ApiResponse.ok(safe);
    }

    @PostMapping("/sessions/logout-others")
    @Transactional
    public ApiResponse<Void> logoutOthers(@AuthenticationPrincipal AuthPrincipal p, HttpServletRequest req) {
        sessionRepo.findByUserIdOrderByCreatedAtDesc(p.userId()).forEach(s -> {
            if (!s.getId().equals(p.sessionId())) {
                s.setRevoked(true);
                sessionRepo.save(s);
            }
        });
        audit.record(p.userId(), p.email(), "LOGOUT_OTHER_DEVICES", "SESSION", String.valueOf(p.sessionId()), req.getRemoteAddr(), "Revoked all other active sessions");
        return ApiResponse.ok("Other sessions revoked.", null);
    }

    @GetMapping("/trusted-devices")
    public ApiResponse<List<TrustedDevice>> trustedDevices(@AuthenticationPrincipal AuthPrincipal p) {
        return ApiResponse.ok(deviceRepo.findByUserIdOrderByLastUsedAtDesc(p.userId()));
    }

    @DeleteMapping("/trusted-devices/{id}")
    @Transactional
    public ApiResponse<Void> revokeDevice(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        TrustedDevice d = deviceRepo.findById(id).orElseThrow(() -> ApiException.notFound("Device not found."));
        if (!d.getUserId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        deviceRepo.delete(d);
        return ApiResponse.ok("Device removed.", null);
    }
}
