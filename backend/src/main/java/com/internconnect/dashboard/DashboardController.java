package com.internconnect.dashboard;

import com.internconnect.application.Application;
import com.internconnect.application.ApplicationRepository;
import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.internship.InternshipController;
import com.internconnect.internship.InternshipRepository;
import com.internconnect.internship.SavedInternshipRepository;
import com.internconnect.notification.NotificationRepository;
import com.internconnect.profile.CompanyRepository;
import com.internconnect.profile.RecruiterProfileRepository;
import com.internconnect.profile.StudentProfile;
import com.internconnect.profile.StudentProfileRepository;
import com.internconnect.subscription.SubscriptionQuotaService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

@RestController
@RequestMapping("/api/v1/dashboards")
public class DashboardController {
    private final UserRepository userRepo;
    private final StudentProfileRepository studentRepo;
    private final RecruiterProfileRepository recruiterRepo;
    private final CompanyRepository companyRepo;
    private final ApplicationRepository appRepo;
    private final SavedInternshipRepository savedRepo;
    private final InternshipRepository internshipRepo;
    private final InternshipController internshipController;
    private final NotificationRepository notifRepo;
    private final SubscriptionQuotaService quotaService;

    public DashboardController(UserRepository userRepo, StudentProfileRepository studentRepo,
                               RecruiterProfileRepository recruiterRepo, CompanyRepository companyRepo,
                               ApplicationRepository appRepo, SavedInternshipRepository savedRepo,
                               InternshipRepository internshipRepo, InternshipController internshipController,
                               NotificationRepository notifRepo, SubscriptionQuotaService quotaService) {
        this.userRepo = userRepo;
        this.studentRepo = studentRepo;
        this.recruiterRepo = recruiterRepo;
        this.companyRepo = companyRepo;
        this.appRepo = appRepo;
        this.savedRepo = savedRepo;
        this.internshipRepo = internshipRepo;
        this.internshipController = internshipController;
        this.notifRepo = notifRepo;
        this.quotaService = quotaService;
    }

    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<Map<String, Object>> student(@AuthenticationPrincipal AuthPrincipal p) {
        User u = userRepo.findById(p.userId()).orElseThrow();
        StudentProfile sp = studentRepo.findById(p.userId()).orElse(new StudentProfile());
        List<Application> apps = appRepo.findByStudentId(p.userId());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Application a : apps) byStatus.merge(a.getStatus(), 1L, Long::sum);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("profileCompletion", sp.completionPercent(u.getFullName(), u.getPhone()));
        out.put("totalApplications", apps.size());
        out.put("applicationsByStatus", byStatus);
        out.put("savedCount", savedRepo.countByStudentId(p.userId()));
        out.put("subscription", quotaService.getUsage(p.userId()));
        out.put("recommended", internshipController.toDtos(internshipRepo.findTop6ByStatusOrderByCreatedAtDesc("ACTIVE"), p.userId()));
        out.put("recentNotifications", notifRepo.findTop5ByUserIdOrderByCreatedAtDesc(p.userId()));
        return ApiResponse.ok(out);
    }

    @GetMapping("/recruiter")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<Map<String, Object>> recruiter(@AuthenticationPrincipal AuthPrincipal p) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalListings", internshipRepo.countByRecruiterId(p.userId()));
        out.put("activeListings", internshipRepo.countByRecruiterIdAndStatus(p.userId(), "ACTIVE"));
        out.put("totalApplications", appRepo.countForRecruiter(p.userId()));
        out.put("shortlistedCount", appRepo.countForRecruiterByStatus(p.userId(), "SHORTLISTED"));
        out.put("selectedCount", appRepo.countForRecruiterByStatus(p.userId(), "SELECTED"));
        recruiterRepo.findById(p.userId()).map(r -> r.getCompanyId()).flatMap(companyRepo::findById)
                .ifPresent(c -> out.put("company", c));
        return ApiResponse.ok(out);
    }
}
