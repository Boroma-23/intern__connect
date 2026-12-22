package com.internconnect.application;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "applications")
public class Application {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "internship_id", nullable = false)
    private Long internshipId;
    @Column(name = "student_id", nullable = false)
    private Long studentId;
    @Column(name = "cover_letter", nullable = false)
    private String coverLetter;
    @Column(name = "availability_note", length = 300)
    private String availabilityNote;
    @Column(name = "portfolio_url", length = 500)
    private String portfolioUrl;
    @Column(name = "resume_snapshot_url", length = 500)
    private String resumeSnapshotUrl;
    @Column(nullable = false, length = 24)
    private String status = "APPLIED";
    @Column(name = "interview_at")
    private Instant interviewAt;
    @Column(name = "interview_notes")
    private String interviewNotes;
    @Column(name = "applied_at", nullable = false)
    private Instant appliedAt = Instant.now();
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public Long getInternshipId() { return internshipId; }
    public void setInternshipId(Long v) { this.internshipId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public String getCoverLetter() { return coverLetter; }
    public void setCoverLetter(String v) { this.coverLetter = v; }
    public String getAvailabilityNote() { return availabilityNote; }
    public void setAvailabilityNote(String v) { this.availabilityNote = v; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String v) { this.portfolioUrl = v; }
    public String getResumeSnapshotUrl() { return resumeSnapshotUrl; }
    public void setResumeSnapshotUrl(String v) { this.resumeSnapshotUrl = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Instant getInterviewAt() { return interviewAt; }
    public void setInterviewAt(Instant v) { this.interviewAt = v; }
    public String getInterviewNotes() { return interviewNotes; }
    public void setInterviewNotes(String v) { this.interviewNotes = v; }
    public Instant getAppliedAt() { return appliedAt; }
}
