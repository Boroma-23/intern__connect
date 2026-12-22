package com.internconnect.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "otp_verifications")
public class OtpVerification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    @Column(nullable = false, length = 180)
    private String target;
    @Column(nullable = false, length = 40)
    private String purpose;
    @Column(name = "code_hash", nullable = false, length = 128)
    private String codeHash;
    @Column(name = "challenge_id", unique = true, length = 64)
    private String challengeId;
    @Column(nullable = false)
    private int attempts = 0;
    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 5;
    @Column(nullable = false)
    private boolean used = false;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "consumed_at")
    private Instant consumedAt;
    @Column(name = "invalidated_at")
    private Instant invalidatedAt;
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant v) { this.consumedAt = v; }
    public Instant getInvalidatedAt() { return invalidatedAt; }
    public void setInvalidatedAt(Instant v) { this.invalidatedAt = v; }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getTarget() { return target; }
    public void setTarget(String v) { this.target = v; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String v) { this.purpose = v; }
    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String v) { this.codeHash = v; }
    public String getChallengeId() { return challengeId; }
    public void setChallengeId(String v) { this.challengeId = v; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int v) { this.attempts = v; }
    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int v) { this.maxAttempts = v; }
    public boolean isUsed() { return used; }
    public void setUsed(boolean v) { this.used = v; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant v) { this.expiresAt = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }
}
