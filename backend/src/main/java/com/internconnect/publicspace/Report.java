package com.internconnect.publicspace;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reports")
public class Report {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;
    @Column(name = "target_type", nullable = false, length = 24)
    private String targetType;
    @Column(name = "target_id", nullable = false)
    private Long targetId;
    @Column(nullable = false, length = 600)
    private String reason;
    @Column(nullable = false, length = 20)
    private String status = "OPEN";
    @Column(name = "resolved_by")
    private Long resolvedBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public Long getId() { return id; }
    public Long getReporterId() { return reporterId; }
    public void setReporterId(Long v) { this.reporterId = v; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String v) { this.targetType = v; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long v) { this.targetId = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Long getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(Long v) { this.resolvedBy = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setResolvedAt(Instant v) { this.resolvedAt = v; }
}
