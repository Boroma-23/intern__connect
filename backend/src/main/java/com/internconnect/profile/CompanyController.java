package com.internconnect.profile;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/companies")
public class CompanyController {
    private final RecruiterProfileRepository recruiterRepo;
    private final CompanyRepository companyRepo;

    public CompanyController(RecruiterProfileRepository recruiterRepo, CompanyRepository companyRepo) {
        this.recruiterRepo = recruiterRepo;
        this.companyRepo = companyRepo;
    }

    public record CompanyReq(@NotBlank String name, String industry, String website, String headquarters, String description, String logoUrl) {}

    @GetMapping("/my")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<Company> myCompany(@AuthenticationPrincipal AuthPrincipal p) {
        RecruiterProfile rp = recruiterRepo.findById(p.userId())
                .orElseThrow(() -> ApiException.notFound("Recruiter profile not found."));
        if (rp.getCompanyId() == null) throw ApiException.notFound("No company linked to recruiter.");
        Company c = companyRepo.findById(rp.getCompanyId())
                .orElseThrow(() -> ApiException.notFound("Company not found."));
        return ApiResponse.ok(c);
    }

    @PutMapping("/my")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Company> updateMyCompany(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody CompanyReq req) {
        RecruiterProfile rp = recruiterRepo.findById(p.userId())
                .orElseThrow(() -> ApiException.notFound("Recruiter profile not found."));
        Company c = rp.getCompanyId() != null ? companyRepo.findById(rp.getCompanyId()).orElse(new Company()) : new Company();
        c.setName(req.name().trim());
        c.setIndustry(req.industry());
        c.setWebsite(req.website());
        c.setHeadquarters(req.headquarters());
        c.setDescription(req.description());
        if (req.logoUrl() != null) c.setLogoUrl(req.logoUrl());
        c = companyRepo.save(c);
        if (rp.getCompanyId() == null) {
            rp.setCompanyId(c.getId());
            recruiterRepo.save(rp);
        }
        return ApiResponse.ok("Company profile updated.", c);
    }
}
