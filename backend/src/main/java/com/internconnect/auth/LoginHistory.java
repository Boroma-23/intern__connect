package com.internconnect.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "login_history")
public class LoginHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "email_attempted", length = 180)
    private String emailAttempted;
    @Column(name = "ip_address", length = 64)
    private String ipAddress;
    @Column(name = "device_type", length = 30)
    private String deviceType;
    @Column(length = 60)
    private String browser;
    @Column(name = "user_agent", length = 500)
    private String userAgent;
    @Column(nullable = false)
    private boolean success;
    @Column(nullable = false)
    private boolean suspicious = false;
    @Column(length = 240)
    private String reason;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getEmailAttempted() { return emailAttempted; }
    public void setEmailAttempted(String v) { this.emailAttempted = v; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String v) { this.ipAddress = v; }
    public String getDeviceType() { return deviceType; }
    public void setDeviceType(String v) { this.deviceType = v; }
    public String getBrowser() { return browser; }
    public void setBrowser(String v) { this.browser = v; }
    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String v) { this.userAgent = v; }
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean v) { this.success = v; }
    public boolean isSuspicious() { return suspicious; }
    public void setSuspicious(boolean v) { this.suspicious = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public Instant getCreatedAt() { return createdAt; }
}
