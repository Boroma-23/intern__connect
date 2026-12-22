package com.internconnect.internship;

import com.internconnect.application.ApplicationRepository;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.PageResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.profile.Company;
import com.internconnect.profile.CompanyRepository;
import com.internconnect.profile.RecruiterProfile;
import com.internconnect.profile.RecruiterProfileRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1/internships")
public class InternshipController {
    private final InternshipRepository repo;
    private final CompanyRepository companyRepo;
    private final RecruiterProfileRepository recruiterRepo;
    private final SavedInternshipRepository savedRepo;
    private final ApplicationRepository appRepo;

    public InternshipController(InternshipRepository repo, CompanyRepository companyRepo,
                                RecruiterProfileRepository recruiterRepo, SavedInternshipRepository savedRepo,
                                ApplicationRepository appRepo) {
        this.repo = repo;
        this.companyRepo = companyRepo;
        this.recruiterRepo = recruiterRepo;
        this.savedRepo = savedRepo;
        this.appRepo = appRepo;
    }

    public record CreateListingReq(
            @NotBlank String title,
            String opportunityType,
            @NotBlank String category,
            @NotBlank String location,
            @NotBlank String workMode,
            @NotBlank String employmentType,
            Integer durationMonths,
            BigDecimal stipendAmount,
            String stipendType,
            LocalDate startDate,
            Integer openings,
            @NotBlank String description,
            @NotBlank String responsibilities,
            String eligibility,
            String perks,
            LocalDate applicationDeadline,
            List<String> skills
    ) {}

    public record StatusReq(@NotBlank String status) {}

    @GetMapping("/homepage")
    public ApiResponse<Map<String, Object>> homepage(@AuthenticationPrincipal AuthPrincipal p) {
        Long studentId = p != null ? p.userId() : null;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("featured", toDtos(repo.findTop6ByStatusAndFeaturedTrueOrderByCreatedAtDesc("ACTIVE"), studentId));
        out.put("recent", toDtos(repo.findTop6ByStatusOrderByCreatedAtDesc("ACTIVE"), studentId));
        out.put("remote", toDtos(repo.findTop6ByStatusAndWorkModeOrderByCreatedAtDesc("ACTIVE", "REMOTE"), studentId));
        out.put("partTime", toDtos(repo.findTop6ByStatusAndEmploymentTypeOrderByCreatedAtDesc("ACTIVE", "PART_TIME"), studentId));

        List<Map<String, Object>> companyList = new ArrayList<>();
        for (Company c : companyRepo.findAll()) {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.getId());
            cm.put("name", c.getName());
            cm.put("industry", c.getIndustry());
            cm.put("verified", c.isVerified());
            cm.put("openListings", repo.countByCompanyIdAndStatus(c.getId(), "ACTIVE"));
            companyList.add(cm);
        }
        out.put("companies", companyList);
        return ApiResponse.ok(out);
    }

    @GetMapping
    public ApiResponse<PageResponse<Map<String, Object>>> search(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) BigDecimal minStipend,
            @RequestParam(required = false) Integer maxDuration,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal AuthPrincipal p
    ) {
        Sort s = switch (sort) {
            case "stipend_desc" -> Sort.by(Sort.Direction.DESC, "stipendAmount");
            case "deadline" -> Sort.by(Sort.Direction.ASC, "applicationDeadline");
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "featured").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        };

        Specification<Internship> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            preds.add(cb.equal(root.get("status"), "ACTIVE"));
            if (notBlank(type)) preds.add(cb.equal(root.get("opportunityType"), type.trim().toUpperCase()));
            if (notBlank(category)) preds.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            if (notBlank(location)) preds.add(cb.like(cb.lower(root.get("location")), "%" + location.trim().toLowerCase() + "%"));
            if (notBlank(workMode)) preds.add(cb.equal(root.get("workMode"), workMode.trim().toUpperCase()));
            if (notBlank(employmentType)) preds.add(cb.equal(root.get("employmentType"), employmentType.trim().toUpperCase()));
            if (minStipend != null) preds.add(cb.greaterThanOrEqualTo(root.get("stipendAmount"), minStipend));
            if (maxDuration != null) preds.add(cb.lessThanOrEqualTo(root.get("durationMonths"), maxDuration));
            if (startDate != null) preds.add(cb.lessThanOrEqualTo(root.get("startDate"), startDate));
            if (notBlank(q)) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                query.distinct(true);
                Join<Internship, String> skillsJoin = root.joinSet("skills", JoinType.LEFT);
                preds.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("category")), pattern),
                        cb.like(cb.lower(root.get("location")), pattern),
                        cb.like(cb.lower(skillsJoin), pattern)
                ));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };

        PageRequest pr = PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), s);
        Page<Internship> pg = repo.findAll(spec, pr);
        Long studentId = p != null ? p.userId() : null;
        return ApiResponse.ok(new PageResponse<>(toDtos(pg.getContent(), studentId), pg.getNumber(), pg.getSize(),
                pg.getTotalElements(), pg.getTotalPages(), pg.isLast()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
        Internship i = repo.findById(id).orElseThrow(() -> ApiException.notFound("Listing not found."));
        if (!"ACTIVE".equals(i.getStatus())) {
            boolean owner = p != null && i.getRecruiterId().equals(p.userId());
            boolean admin = p != null && p.role() == com.internconnect.auth.User.Role.ADMIN;
            if (!owner && !admin) throw ApiException.notFound("Listing not found.");
        }
        return ApiResponse.ok(toDto(i, p != null ? p.userId() : null, true));
    }

    @GetMapping("/recruiter/my")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApiResponse<List<Map<String, Object>>> myListings(@AuthenticationPrincipal AuthPrincipal p) {
        List<Internship> list = repo.findByRecruiterIdOrderByCreatedAtDesc(p.userId());
        return ApiResponse.ok(toDtos(list, null));
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Map<String, Object>> create(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody CreateListingReq req) {
        RecruiterProfile rp = recruiterRepo.findById(p.userId())
                .orElseThrow(() -> ApiException.badRequest("Recruiter profile missing."));
        if (rp.getCompanyId() == null) throw ApiException.badRequest("Complete your company profile before posting.");

        Internship i = new Internship();
        i.setCompanyId(rp.getCompanyId());
        i.setRecruiterId(p.userId());
        applyReq(i, req);
        i.setStatus("PENDING_APPROVAL");
        i = repo.save(i);
        return ApiResponse.ok("Listing submitted for admin approval.", toDto(i, null, true));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Map<String, Object>> update(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody CreateListingReq req) {
        Internship i = ownedListing(p, id);
        applyReq(i, req);
        i = repo.save(i);
        return ApiResponse.ok("Listing updated.", toDto(i, null, true));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Map<String, Object>> updateStatus(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody StatusReq req) {
        Internship i = ownedListing(p, id);
        String next = req.status().trim().toUpperCase();
        String current = i.getStatus();
        boolean allowed = switch (current) {
            case "DRAFT" -> "PENDING_APPROVAL".equals(next);
            case "ACTIVE" -> Set.of("PAUSED", "CLOSED").contains(next);
            case "PAUSED" -> Set.of("ACTIVE", "CLOSED").contains(next);
            default -> false; // Recruiters cannot approve, reopen closed, or revive rejected listings.
        };
        if (!allowed) throw ApiException.forbidden("This listing cannot transition from " + current + " to " + next + ". Admin approval is required where applicable.");
        i.setStatus(next);
        i = repo.save(i);
        return ApiResponse.ok("Status updated.", toDto(i, null, false));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        Internship i = ownedListing(p, id);
        repo.delete(i);
        return ApiResponse.ok("Listing deleted.", null);
    }

    private Internship ownedListing(AuthPrincipal p, Long id) {
        Internship i = repo.findById(id).orElseThrow(() -> ApiException.notFound("Listing not found."));
        if (!i.getRecruiterId().equals(p.userId())) throw ApiException.forbidden("You can only modify your own listings.");
        return i;
    }

    private void applyReq(Internship i, CreateListingReq req) {
        i.setTitle(req.title().trim());
        i.setOpportunityType(notBlank(req.opportunityType()) ? req.opportunityType().trim().toUpperCase() : "INTERNSHIP");
        i.setCategory(req.category().trim());
        i.setLocation(req.location().trim());
        i.setWorkMode(req.workMode().trim().toUpperCase());
        i.setEmploymentType(req.employmentType().trim().toUpperCase());
        i.setDurationMonths(req.durationMonths());
        i.setStipendAmount(req.stipendAmount() == null ? BigDecimal.ZERO : req.stipendAmount());
        i.setStipendType(notBlank(req.stipendType()) ? req.stipendType().trim().toUpperCase() : "FIXED");
        i.setStartDate(req.startDate());
        i.setOpenings(req.openings() == null ? 1 : Math.max(1, req.openings()));
        i.setDescription(req.description().trim());
        i.setResponsibilities(req.responsibilities().trim());
        i.setEligibility(req.eligibility());
        i.setPerks(req.perks());
        i.setApplicationDeadline(req.applicationDeadline());
        if (req.skills() != null) {
            i.setSkills(new LinkedHashSet<>(req.skills().stream().map(String::trim).filter(s -> !s.isEmpty()).toList()));
        }
    }

    public List<Map<String, Object>> toDtos(List<Internship> list, Long studentId) {
        return list.stream().map(i -> toDto(i, studentId, false)).toList();
    }

    public Map<String, Object> toDto(Internship i, Long studentId, boolean includeDetails) {
        Company c = companyRepo.findById(i.getCompanyId()).orElse(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("companyId", i.getCompanyId());
        m.put("companyName", c != null ? c.getName() : "Company");
        m.put("companyLogoUrl", c != null ? c.getLogoUrl() : null);
        m.put("companyVerified", c != null && c.isVerified());
        m.put("opportunityType", i.getOpportunityType());
        m.put("title", i.getTitle());
        m.put("category", i.getCategory());
        m.put("location", i.getLocation());
        m.put("workMode", i.getWorkMode());
        m.put("employmentType", i.getEmploymentType());
        m.put("durationMonths", i.getDurationMonths());
        m.put("stipendAmount", i.getStipendAmount());
        m.put("stipendType", i.getStipendType());
        m.put("startDate", i.getStartDate());
        m.put("openings", i.getOpenings());
        m.put("applicationDeadline", i.getApplicationDeadline());
        m.put("status", i.getStatus());
        m.put("featured", i.isFeatured());
        m.put("skills", i.getSkills());
        m.put("applicationCount", appRepo.countByInternshipId(i.getId()));
        if (studentId != null) {
            m.put("saved", savedRepo.existsByStudentIdAndInternshipId(studentId, i.getId()));
            m.put("alreadyApplied", appRepo.existsByInternshipIdAndStudentId(i.getId(), studentId));
        }
        if (includeDetails) {
            m.put("description", i.getDescription());
            m.put("responsibilities", i.getResponsibilities());
            m.put("eligibility", i.getEligibility());
            m.put("perks", i.getPerks());
            m.put("companyDescription", c != null ? c.getDescription() : null);
            m.put("companyWebsite", c != null ? c.getWebsite() : null);
        }
        return m;
    }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
