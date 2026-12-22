package com.internconnect.subscription;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "subscriptions")
public class Subscription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "plan_id", nullable = false)
    private Long planId;
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";
    @Column(name = "starts_at", nullable = false)
    private Instant startsAt = Instant.now();
    @Column(name = "ends_at")
    private Instant endsAt;
    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew = false;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant v) { this.startsAt = v; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant v) { this.endsAt = v; }
    public boolean isAutoRenew() { return autoRenew; }
    public void setAutoRenew(boolean v) { this.autoRenew = v; }
}
