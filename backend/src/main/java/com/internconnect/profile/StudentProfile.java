package com.internconnect.profile;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {
    @Id @Column(name = "user_id")
    private Long userId;
    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;
    @Column(length = 120)
    private String location;
    @Column(length = 180)
    private String college;
    @Column(length = 140)
    private String degree;
    @Column(name = "graduation_year")
    private Integer graduationYear;
    private String bio;
    private String skills;
    private String projects;
    private String certifications;
    private String achievements;
    @Column(name = "work_experience")
    private String workExperience;
    @Column(name = "portfolio_url", length = 500)
    private String portfolioUrl;
    @Column(name = "resume_url", length = 500)
    private String resumeUrl;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }

    public int completionPercent(String fullName, String phone) {
        int total = 12, filled = 0;
        if (notBlank(fullName)) filled++;
        if (notBlank(phone)) filled++;
        if (notBlank(location)) filled++;
        if (notBlank(college)) filled++;
        if (notBlank(degree)) filled++;
        if (graduationYear != null) filled++;
        if (notBlank(bio)) filled++;
        if (notBlank(skills)) filled++;
        if (notBlank(projects)) filled++;
        if (notBlank(certifications)) filled++;
        if (notBlank(portfolioUrl)) filled++;
        if (notBlank(resumeUrl)) filled++;
        return (int) Math.round((filled * 100.0) / total);
    }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }

    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String v) { this.avatarUrl = v; }
    public String getLocation() { return location; }
    public void setLocation(String v) { this.location = v; }
    public String getCollege() { return college; }
    public void setCollege(String v) { this.college = v; }
    public String getDegree() { return degree; }
    public void setDegree(String v) { this.degree = v; }
    public Integer getGraduationYear() { return graduationYear; }
    public void setGraduationYear(Integer v) { this.graduationYear = v; }
    public String getBio() { return bio; }
    public void setBio(String v) { this.bio = v; }
    public String getSkills() { return skills; }
    public void setSkills(String v) { this.skills = v; }
    public String getProjects() { return projects; }
    public void setProjects(String v) { this.projects = v; }
    public String getCertifications() { return certifications; }
    public void setCertifications(String v) { this.certifications = v; }
    public String getAchievements() { return achievements; }
    public void setAchievements(String v) { this.achievements = v; }
    public String getWorkExperience() { return workExperience; }
    public void setWorkExperience(String v) { this.workExperience = v; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String v) { this.portfolioUrl = v; }
    public String getResumeUrl() { return resumeUrl; }
    public void setResumeUrl(String v) { this.resumeUrl = v; }
}
