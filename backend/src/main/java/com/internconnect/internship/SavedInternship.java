package com.internconnect.internship;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "saved_internships")
public class SavedInternship {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "student_id", nullable = false)
    private Long studentId;
    @Column(name = "internship_id", nullable = false)
    private Long internshipId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getInternshipId() { return internshipId; }
    public void setInternshipId(Long v) { this.internshipId = v; }
    public Instant getCreatedAt() { return createdAt; }
}
