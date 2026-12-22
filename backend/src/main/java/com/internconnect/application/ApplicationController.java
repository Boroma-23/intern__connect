package com.internconnect.application;

import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.PageResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.internship.Internship;
import com.internconnect.internship.InternshipRepository;
import com.internconnect.notification.NotificationService;
import com.internconnect.profile.Company;
import com.internconnect.profile.CompanyRepository;
import com.internconnect.profile.StudentProfileRepository;
import com.internconnect.subscription.SubscriptionQuotaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {
    private static final Set<String> VALID_STATUSES = Set.of(
            "APPLIED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW", "SELECTED", "REJECTED", "WITHDRAWN"
    );
    private final ApplicationRepository appRepo;
    private final InternshipRepository internshipRepo;
    private final CompanyRepository companyRepo;
    private final UserRepository userRepo;
    private final StudentProfileRepository studentProfileRepo;
    private final SubscriptionQuotaService quotaService;
    private final NotificationService notifications;

    public ApplicationController(ApplicationRepository appRepo, InternshipRepository internshipRepo,
                                 CompanyRepository companyRepo, UserRepository userRepo,
                                 StudentProfileRepository studentProfileRepo,
                                 SubscriptionQuotaService quotaService, NotificationService notifications) {
        this.appRepo = appRepo;
        this.internshipRepo = internshipRepo;
        this.companyRepo = companyRepo;
        this.userRepo = userRepo;
        this.studentProfileRepo = studentProfileRepo;
        this.quotaService = quotaService;
        this.notifications = notifications;
    }

    public record ApplyReq(
            @NotNull Long internshipId,
            @NotBlank @Size(min = 20, max = 4000) String coverLetter,
            String availabilityNote,
            String portfolioUrl
    ) {}
    public record UpdateStatusReq(@NotBlank String status, Instant interviewAt, String interviewNotes) {}

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ApiResponse<Map<String, Object>> apply(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ApplyReq req) {
        // Serialize applications for this student so concurrent requests cannot exceed the monthly plan quota.
        userRepo.findLockedById(p.userId())
                .orElseThrow(() -> ApiException.unauthorized("Student account unavailable."));
        Internship listing = internshipRepo.findById(req.internshipId())
                .orElseThrow(() -> ApiException.notFound("Internship not found."));
        if (!"ACTIVE".equals(listing.getStatus())) {
            throw ApiException.badRequest("This listing is no longer accepting applications.");
        }
        if (appRepo.existsByInternshipIdAndStudentId(listing.getId(), p.userId())) {
            throw ApiException.conflict("You have already applied to this opportunity.");
        }

        // Server-side transactional monthly quota enforcement
        Map<String, Object> usage = quotaService.getUsage(p.userId());
        if (!Boolean.TRUE.equals(usage.get("canApply"))) {
            throw ApiException.forbidden("Monthly application limit reached for your " + usage.get("planName")
                    + " plan (" + usage.get("usedThisMonth") + "/" + usage.get("monthlyLimit") + "). Upgrade your plan to apply more.");
        }

        Application app = new Application();
        app.setInternshipId(listing.getId());
        app.setStudentId(p.userId());
        app.setCoverLetter(req.coverLetter().trim());
        app.setAvailabilityNote(req.availabilityNote());
        app.setPortfolioUrl(req.portfolioUrl());
        studentProfileRepo.findById(p.userId()).ifPresent(sp -> app.setResumeSnapshotUrl(sp.getResumeUrl()));
        app.setStatus("APPLIED");
        Application saved = appRepo.save(app);

        notifications.notify(p.userId(), "APPLICATION", "Application Submitted",
                "You applied to " + listing.getTitle() + ".");
        notifications.notify(listing.getRecruiterId(), "APPLICATION", "New Applicant Received",
                "A student applied to " + listing.getTitle() + ".");

        return ApiResponse.ok("Application submitted.", toDto(saved));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<PageResponse<Map<String, Object>>> myApplications(
            @AuthenticationPrincipal AuthPrincipal p,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<Application> pg = appRepo.findByStudentIdOrderByAppliedAtDesc(p.userId(),
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        return ApiResponse.ok(new PageResponse<>(pg.getContent().stream().map(this::toDto).toList(),
                pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages(), pg.isLast()));
    }

    @PatchMapping("/{id}/withdraw")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ApiResponse<Map<String, Object>> withdraw(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        Application a = appRepo.findById(id).orElseThrow(() -> ApiException.notFound("Application not found."));
        if (!a.getStudentId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        a.setStatus("WITHDRAWN");
        return ApiResponse.ok("Application withdrawn.", toDto(appRepo.save(a)));
    }

    @GetMapping("/recruiter")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<List<Map<String, Object>>> recruiterApplications(@AuthenticationPrincipal AuthPrincipal p) {
        return ApiResponse.ok(appRepo.findForRecruiter(p.userId()).stream().map(this::toDto).toList());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Map<String, Object>> updateStatus(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                         @Valid @RequestBody UpdateStatusReq req) {
        Application a = appRepo.findById(id).orElseThrow(() -> ApiException.notFound("Application not found."));
        Internship listing = internshipRepo.findById(a.getInternshipId()).orElseThrow();
        if (!listing.getRecruiterId().equals(p.userId())) {
            throw ApiException.forbidden("You can only manage applicants for your own listings.");
        }
        String next = req.status().trim().toUpperCase();
        if (!Set.of("UNDER_REVIEW", "SHORTLISTED", "INTERVIEW", "SELECTED", "REJECTED").contains(next)) {
            throw ApiException.badRequest("Recruiters may set an application to UNDER_REVIEW, SHORTLISTED, INTERVIEW, SELECTED, or REJECTED.");
        }
        if ("WITHDRAWN".equals(a.getStatus())) {
            throw ApiException.conflict("A withdrawn application cannot be changed by a recruiter.");
        }
        if (Set.of("SELECTED", "REJECTED").contains(a.getStatus())) {
            throw ApiException.conflict("A final application decision cannot be changed.");
        }
        a.setStatus(next);
        if (req.interviewAt() != null) a.setInterviewAt(req.interviewAt());
        if (req.interviewNotes() != null) a.setInterviewNotes(req.interviewNotes());
        a = appRepo.save(a);

        User student = userRepo.findById(a.getStudentId()).orElse(null);
        notifications.notifyAndEmail(a.getStudentId(), student != null ? student.getEmail() : null,
                "APPLICATION", "Application Status Updated",
                "Your application for " + listing.getTitle() + " is now " + next.replace('_', ' ') + ".");
        return ApiResponse.ok("Status updated.", toDto(a));
    }

    private Map<String, Object> toDto(Application a) {
        Internship listing = internshipRepo.findById(a.getInternshipId()).orElse(null);
        Company company = listing != null ? companyRepo.findById(listing.getCompanyId()).orElse(null) : null;
        User student = userRepo.findById(a.getStudentId()).orElse(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("internshipId", a.getInternshipId());
        m.put("internshipTitle", listing != null ? listing.getTitle() : "Listing");
        m.put("companyName", company != null ? company.getName() : "");
        m.put("studentId", a.getStudentId());
        m.put("studentName", student != null ? student.getFullName() : "");
        m.put("studentEmail", student != null ? student.getEmail() : "");
        m.put("coverLetter", a.getCoverLetter());
        m.put("availabilityNote", a.getAvailabilityNote());
        m.put("portfolioUrl", a.getPortfolioUrl());
        m.put("resumeSnapshotUrl", a.getResumeSnapshotUrl());
        m.put("status", a.getStatus());
        m.put("interviewAt", a.getInterviewAt());
        m.put("interviewNotes", a.getInterviewNotes());
        m.put("appliedAt", a.getAppliedAt());
        return m;
    }
}
