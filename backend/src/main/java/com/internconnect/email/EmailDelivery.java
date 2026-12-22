package com.internconnect.email;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "email_deliveries")
public class EmailDelivery {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 180)
    private String recipient;
    @Column(nullable = false, length = 60)
    private String template;
    @Column(nullable = false, length = 200)
    private String subject;
    @Column(nullable = false, length = 20)
    private String provider;
    @Column(name = "provider_message_id", length = 200)
    private String providerMessageId;
    @Column(nullable = false, length = 20)
    private String status;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "error_message", length = 500)
    private String errorMessage;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String v) { this.recipient = v; }
    public String getTemplate() { return template; }
    public void setTemplate(String v) { this.template = v; }
    public String getSubject() { return subject; }
    public void setSubject(String v) { this.subject = v; }
    public String getProvider() { return provider; }
    public void setProvider(String v) { this.provider = v; }
    public String getProviderMessageId() { return providerMessageId; }
    public void setProviderMessageId(String v) { this.providerMessageId = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int v) { this.attempts = v; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String v) { this.errorMessage = v; }
    public Instant getCreatedAt() { return createdAt; }
}
