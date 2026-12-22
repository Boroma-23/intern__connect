package com.internconnect.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "trusted_devices")
public class TrustedDevice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "device_name", nullable = false, length = 140)
    private String deviceName;
    @Column(name = "device_fingerprint", nullable = false, length = 128)
    private String deviceFingerprint;
    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt = Instant.now();
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String v) { this.deviceName = v; }
    public String getDeviceFingerprint() { return deviceFingerprint; }
    public void setDeviceFingerprint(String v) { this.deviceFingerprint = v; }
    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant v) { this.lastUsedAt = v; }
    public Instant getCreatedAt() { return createdAt; }
}
