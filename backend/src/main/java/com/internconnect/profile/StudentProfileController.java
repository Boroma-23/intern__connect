package com.internconnect.profile;

import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/students")
public class StudentProfileController {
    private final UserRepository userRepo;
    private final StudentProfileRepository profileRepo;

    public StudentProfileController(UserRepository userRepo, StudentProfileRepository profileRepo) {
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
    }

    public record ProfileReq(
            String fullName, String phone, String avatarUrl, String location,
            String college, String degree, Integer graduationYear, String bio,
            String skills, String projects, String certifications, String achievements,
            String workExperience, String portfolioUrl, String resumeUrl
    ) {}

    @GetMapping("/profile")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<Map<String, Object>> getProfile(@AuthenticationPrincipal AuthPrincipal p) {
        User u = userRepo.findById(p.userId()).orElseThrow();
        StudentProfile sp = profileRepo.findById(p.userId()).orElseGet(() -> {
            StudentProfile np = new StudentProfile();
            np.setUserId(p.userId());
            return profileRepo.save(np);
        });
        return ApiResponse.ok(toMap(u, sp));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ApiResponse<Map<String, Object>> updateProfile(@AuthenticationPrincipal AuthPrincipal p, @RequestBody ProfileReq req) {
        User u = userRepo.findById(p.userId()).orElseThrow();
        if (req.fullName() != null && !req.fullName().isBlank()) u.setFullName(req.fullName().trim());
        if (req.phone() != null) u.setPhone(req.phone().isBlank() ? null : req.phone().trim());
        userRepo.save(u);

        StudentProfile sp = profileRepo.findById(p.userId()).orElseGet(() -> {
            StudentProfile np = new StudentProfile();
            np.setUserId(p.userId());
            return np;
        });
        sp.setAvatarUrl(req.avatarUrl());
        sp.setLocation(req.location());
        sp.setCollege(req.college());
        sp.setDegree(req.degree());
        sp.setGraduationYear(req.graduationYear());
        sp.setBio(req.bio());
        sp.setSkills(req.skills());
        sp.setProjects(req.projects());
        sp.setCertifications(req.certifications());
        sp.setAchievements(req.achievements());
        sp.setWorkExperience(req.workExperience());
        sp.setPortfolioUrl(req.portfolioUrl());
        sp.setResumeUrl(req.resumeUrl());
        sp = profileRepo.save(sp);
        return ApiResponse.ok("Profile updated.", toMap(u, sp));
    }

    private Map<String, Object> toMap(User u, StudentProfile sp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", u.getId());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("phone", u.getPhone());
        m.put("avatarUrl", sp.getAvatarUrl());
        m.put("location", sp.getLocation());
        m.put("college", sp.getCollege());
        m.put("degree", sp.getDegree());
        m.put("graduationYear", sp.getGraduationYear());
        m.put("bio", sp.getBio());
        m.put("skills", sp.getSkills());
        m.put("projects", sp.getProjects());
        m.put("certifications", sp.getCertifications());
        m.put("achievements", sp.getAchievements());
        m.put("workExperience", sp.getWorkExperience());
        m.put("portfolioUrl", sp.getPortfolioUrl());
        m.put("resumeUrl", sp.getResumeUrl());
        m.put("profileCompletion", sp.completionPercent(u.getFullName(), u.getPhone()));
        return m;
    }
}
