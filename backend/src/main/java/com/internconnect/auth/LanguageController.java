package com.internconnect.auth;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.AuditService;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/language")
public class LanguageController {
    private static final Set<String> NON_FRENCH = Set.of("en", "es", "hi", "pt", "zh");
    private final UserRepository userRepo;
    private final OtpService otpService;
    private final AuditService audit;

    public LanguageController(UserRepository userRepo, OtpService otpService, AuditService audit) {
        this.userRepo = userRepo;
        this.otpService = otpService;
        this.audit = audit;
    }

    public record LanguageReq(@NotBlank String language) {}
    public record FrenchOtpVerifyReq(@NotBlank String otp) {}

    @PutMapping("/preference")
    @Transactional
    public ApiResponse<Map<String, Object>> updatePreference(@AuthenticationPrincipal AuthPrincipal p,
                                                             @Valid @RequestBody LanguageReq req) {
        String code = req.language().trim().toLowerCase();
        if ("fr".equals(code)) {
            throw ApiException.badRequest("Switching to French requires email OTP verification via /api/v1/language/french/request-otp.");
        }
        if (!NON_FRENCH.contains(code)) {
            throw ApiException.badRequest("Unsupported language code: " + code);
        }
        User u = userRepo.findById(p.userId()).orElseThrow();
        u.setPreferredLanguage(code);
        userRepo.save(u);
        return ApiResponse.ok(Map.of("language", code));
    }

    @PostMapping("/french/request-otp")
    @Transactional
    public ApiResponse<Void> requestFrenchOtp(@AuthenticationPrincipal AuthPrincipal p, HttpServletRequest http) {
        User u = userRepo.findById(p.userId()).orElseThrow();
        otpService.issueOtp(u.getId(), u.getEmail(), "FRENCH_LANGUAGE", false, "InternConnect French Language Verification");
        audit.record(u.getId(), u.getEmail(), "FRENCH_OTP_REQUESTED", "USER", String.valueOf(u.getId()), http.getRemoteAddr(), "Explicit French switch OTP requested");
        return ApiResponse.ok("Verification OTP sent to your email.", null);
    }

    @PostMapping("/french/verify-otp")
    @Transactional
    public ApiResponse<Map<String, Object>> verifyFrenchOtp(@AuthenticationPrincipal AuthPrincipal p,
                                                            @Valid @RequestBody FrenchOtpVerifyReq req,
                                                            HttpServletRequest http) {
        User u = userRepo.findById(p.userId()).orElseThrow();
        otpService.verifyLatest(u.getEmail(), "FRENCH_LANGUAGE", req.otp());
        u.setFrenchVerified(true);
        u.setPreferredLanguage("fr");
        userRepo.save(u);
        audit.record(u.getId(), u.getEmail(), "FRENCH_LANGUAGE_VERIFIED", "USER", String.valueOf(u.getId()), http.getRemoteAddr(), "Switched language to fr");
        return ApiResponse.ok("French language verified and enabled.", Map.of("language", "fr", "frenchVerified", true));
    }
}
