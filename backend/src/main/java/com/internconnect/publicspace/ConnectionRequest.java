package com.internconnect.publicspace;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "connection_requests")
public class ConnectionRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "sender_id", nullable = false)
    private Long senderId;
    @Column(name = "receiver_id", nullable = false)
    private Long receiverId;
    @Column(nullable = false, length = 16)
    private String status = "PENDING";
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "responded_at")
    private Instant respondedAt;

    public Long getId() { return id; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long v) { this.senderId = v; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long v) { this.receiverId = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setRespondedAt(Instant v) { this.respondedAt = v; }
}
