package com.internconnect.internship;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "internships")
public class Internship {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "company_id", nullable = false)
    private Long companyId;
    @Column(name = "recruiter_id", nullable = false)
    private Long recruiterId;
    @Column(name = "opportunity_type", nullable = false, length = 20)
    private String opportunityType = "INTERNSHIP";
    @Column(nullable = false, length = 180)
    private String title;
    @Column(nullable = false, length = 100)
    private String category;
    @Column(nullable = false, length = 120)
    private String location;
    @Column(name = "work_mode", nullable = false, length = 20)
    private String workMode = "REMOTE";
    @Column(name = "employment_type", nullable = false, length = 20)
    private String employmentType = "FULL_TIME";
    @Column(name = "duration_months")
    private Integer durationMonths;
    @Column(name = "stipend_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal stipendAmount = BigDecimal.ZERO;
    @Column(name = "stipend_type", nullable = false, length = 20)
    private String stipendType = "FIXED";
    @Column(name = "start_date")
    private LocalDate startDate;
    @Column(nullable = false)
    private int openings = 1;
    @Column(nullable = false)
    private String description;
    @Column(nullable = false)
    private String responsibilities;
    private String eligibility;
    private String perks;
    @Column(name = "application_deadline")
    private LocalDate applicationDeadline;
    @Column(nullable = false, length = 24)
    private String status = "PENDING_APPROVAL";
    @Column(nullable = false)
    private boolean featured = false;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "internship_skills", joinColumns = @JoinColumn(name = "internship_id"))
    @Column(name = "skill_name")
    private Set<String> skills = new LinkedHashSet<>();

    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long v) { this.companyId = v; }
    public Long getRecruiterId() { return recruiterId; }
    public void setRecruiterId(Long v) { this.recruiterId = v; }
    public String getOpportunityType() { return opportunityType; }
    public void setOpportunityType(String v) { this.opportunityType = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public String getLocation() { return location; }
    public void setLocation(String v) { this.location = v; }
    public String getWorkMode() { return workMode; }
    public void setWorkMode(String v) { this.workMode = v; }
    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String v) { this.employmentType = v; }
    public Integer getDurationMonths() { return durationMonths; }
    public void setDurationMonths(Integer v) { this.durationMonths = v; }
    public BigDecimal getStipendAmount() { return stipendAmount; }
    public void setStipendAmount(BigDecimal v) { this.stipendAmount = v; }
    public String getStipendType() { return stipendType; }
    public void setStipendType(String v) { this.stipendType = v; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate v) { this.startDate = v; }
    public int getOpenings() { return openings; }
    public void setOpenings(int v) { this.openings = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public String getResponsibilities() { return responsibilities; }
    public void setResponsibilities(String v) { this.responsibilities = v; }
    public String getEligibility() { return eligibility; }
    public void setEligibility(String v) { this.eligibility = v; }
    public String getPerks() { return perks; }
    public void setPerks(String v) { this.perks = v; }
    public LocalDate getApplicationDeadline() { return applicationDeadline; }
    public void setApplicationDeadline(LocalDate v) { this.applicationDeadline = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean v) { this.featured = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<String> getSkills() { return skills; }
    public void setSkills(Set<String> v) { this.skills = v; }
}
