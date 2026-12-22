package com.internconnect.publicspace;

import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportRepository repo;
    public ReportController(ReportRepository repo) { this.repo = repo; }

    public record ReportReq(@NotBlank String targetType, @NotNull Long targetId, @NotBlank String reason) {}

    @PostMapping
    @Transactional
    public ApiResponse<Report> create(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ReportReq req) {
        Report r = new Report();
        r.setReporterId(p.userId());
        r.setTargetType(req.targetType().trim().toUpperCase());
        r.setTargetId(req.targetId());
        r.setReason(req.reason().trim());
        return ApiResponse.ok("Report submitted for moderation.", repo.save(r));
    }
}
