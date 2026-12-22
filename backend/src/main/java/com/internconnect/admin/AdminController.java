package com.internconnect.admin;

import com.internconnect.application.ApplicationRepository;
import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.*;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.internship.Internship;
import com.internconnect.internship.InternshipController;
import com.internconnect.internship.InternshipRepository;
import com.internconnect.profile.CompanyRepository;
import com.internconnect.publicspace.Report;
import com.internconnect.publicspace.ReportRepository;
import com.internconnect.subscription.Payment;
import com.internconnect.subscription.PaymentRepository;
import com.internconnect.subscription.SubscriptionPlanRepository;
import com.internconnect.subscription.SubscriptionRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final InternshipRepository internshipRepo;
    private final InternshipController internshipController;
    private final ApplicationRepository appRepo;
    private final ReportRepository reportRepo;
    private final PaymentRepository paymentRepo;
    private final SubscriptionRepository subRepo;
    private final SubscriptionPlanRepository planRepo;
    private final AuditLogRepository auditRepo;
    private final AuditService audit;

    public AdminController(UserRepository userRepo, CompanyRepository companyRepo,
                           InternshipRepository internshipRepo, InternshipController internshipController,
                           ApplicationRepository appRepo, ReportRepository reportRepo,
                           PaymentRepository paymentRepo, SubscriptionRepository subRepo,
                           SubscriptionPlanRepository planRepo, AuditLogRepository auditRepo,
                           AuditService audit) {
        this.userRepo = userRepo;
        this.companyRepo = companyRepo;
        this.internshipRepo = internshipRepo;
        this.internshipController = internshipController;
        this.appRepo = appRepo;
        this.reportRepo = reportRepo;
        this.paymentRepo = paymentRepo;
        this.subRepo = subRepo;
        this.planRepo = planRepo;
        this.auditRepo = auditRepo;
        this.audit = audit;
    }

    public record SuspensionReq(boolean suspended, String reason) {}
    public record StatusReq(@NotBlank String status) {}

    @GetMapping("/analytics")
    public ApiResponse<Map<String, Object>> analytics() {
        long freeId = planRepo.findByCodeIgnoreCase("FREE").map(p -> p.getId()).orElse(-1L);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalStudents", userRepo.countByRole(User.Role.STUDENT));
        m.put("totalRecruiters", userRepo.countByRole(User.Role.RECRUITER));
        m.put("activeInternships", internshipRepo.countByStatus("ACTIVE"));
        m.put("pendingInternships", internshipRepo.countByStatus("PENDING_APPROVAL"));
        m.put("totalApplications", appRepo.count());
        m.put("verifiedRevenuePaise", paymentRepo.sumCapturedRevenuePaise());
        m.put("openReports", reportRepo.countByStatus("OPEN"));
        m.put("verifiedCompanies", companyRepo.countByVerifiedTrue());
        m.put("activePaidSubscriptions", subRepo.countByStatusAndPlanIdNot("ACTIVE", freeId));
        return ApiResponse.ok(m);
    }

    @GetMapping("/users")
    public ApiResponse<PageResponse<Map<String, Object>>> users(@RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "30") int size) {
        Page<User> pg = userRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, size)));
        List<Map<String, Object>> rows = pg.getContent().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("fullName", u.getFullName());
            m.put("email", u.getEmail());
            m.put("role", u.getRole().name());
            m.put("suspended", u.isSuspended());
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).toList();
        return ApiResponse.ok(new PageResponse<>(rows, pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages(), pg.isLast()));
    }

    @PatchMapping("/users/{id}/suspension")
    @Transactional
    public ApiResponse<Void> suspendUser(@AuthenticationPrincipal AuthPrincipal admin, @PathVariable Long id,
                                         @RequestBody SuspensionReq req, HttpServletRequest http) {
        User u = userRepo.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
        if (u.getRole() == User.Role.ADMIN) throw ApiException.forbidden("Cannot suspend another admin.");
        u.setSuspended(req.suspended());
        u.setSuspensionReason(req.reason());
        userRepo.save(u);
        audit.record(admin.userId(), admin.email(), req.suspended() ? "USER_SUSPENDED" : "USER_REINSTATED",
                "USER", String.valueOf(id), http.getRemoteAddr(), req.reason());
        return ApiResponse.ok("User suspension status updated.", null);
    }

    @GetMapping("/internships")
    public ApiResponse<PageResponse<Map<String, Object>>> internships(@RequestParam(defaultValue = "0") int page,
                                                                      @RequestParam(defaultValue = "30") int size) {
        Page<Internship> pg = internshipRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, size)));
        return ApiResponse.ok(new PageResponse<>(internshipController.toDtos(pg.getContent(), null),
                pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages(), pg.isLast()));
    }

    @PatchMapping("/internships/{id}/status")
    @Transactional
    public ApiResponse<Void> moderateInternship(@AuthenticationPrincipal AuthPrincipal admin, @PathVariable Long id,
                                                @Valid @RequestBody StatusReq req, HttpServletRequest http) {
        Internship i = internshipRepo.findById(id).orElseThrow(() -> ApiException.notFound("Listing not found."));
        String next = req.status().trim().toUpperCase();
        if (!Set.of("DRAFT", "PENDING_APPROVAL", "ACTIVE", "PAUSED", "CLOSED", "REJECTED").contains(next)) {
            throw ApiException.badRequest("Invalid internship status.");
        }
        i.setStatus(next);
        internshipRepo.save(i);
        audit.record(admin.userId(), admin.email(), "INTERNSHIP_MODERATED", "INTERNSHIP", String.valueOf(id),
                http.getRemoteAddr(), "Status=" + next);
        return ApiResponse.ok("Moderation applied.", null);
    }

    @GetMapping("/reports")
    public ApiResponse<PageResponse<Report>> reports(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "30") int size) {
        return ApiResponse.ok(PageResponse.from(reportRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, size)))));
    }

    @PatchMapping("/reports/{id}")
    @Transactional
    public ApiResponse<Report> resolveReport(@AuthenticationPrincipal AuthPrincipal admin, @PathVariable Long id,
                                             @Valid @RequestBody StatusReq req, HttpServletRequest http) {
        Report r = reportRepo.findById(id).orElseThrow(() -> ApiException.notFound("Report not found."));
        String next = req.status().trim().toUpperCase();
        if (!Set.of("RESOLVED", "DISMISSED").contains(next)) {
            throw ApiException.badRequest("Report status must be RESOLVED or DISMISSED.");
        }
        r.setStatus(next);
        r.setResolvedBy(admin.userId());
        r.setResolvedAt(Instant.now());
        r = reportRepo.save(r);
        audit.record(admin.userId(), admin.email(), "REPORT_UPDATED", "REPORT", String.valueOf(id), http.getRemoteAddr(), "Status=" + r.getStatus());
        return ApiResponse.ok(r);
    }

    @GetMapping("/payments")
    public ApiResponse<PageResponse<Map<String, Object>>> payments(@RequestParam(defaultValue = "0") int page,
                                                                   @RequestParam(defaultValue = "30") int size) {
        Page<Payment> pg = paymentRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, size)));
        List<Map<String, Object>> rows = pg.getContent().stream().map(pay -> {
            User u = userRepo.findById(pay.getUserId()).orElse(null);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", pay.getId());
            m.put("userEmail", u != null ? u.getEmail() : "");
            m.put("purpose", pay.getPurpose());
            m.put("amountPaise", pay.getAmountPaise());
            m.put("status", pay.getStatus());
            m.put("razorpayOrderId", pay.getRazorpayOrderId());
            m.put("createdAt", pay.getCreatedAt());
            return m;
        }).toList();
        return ApiResponse.ok(new PageResponse<>(rows, pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages(), pg.isLast()));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<PageResponse<AuditLog>> auditLogs(@RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "50") int size) {
        return ApiResponse.ok(PageResponse.from(auditRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, size)))));
    }
}
