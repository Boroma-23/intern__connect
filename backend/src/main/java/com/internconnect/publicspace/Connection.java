package com.internconnect.publicspace;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "connections")
public class Connection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_a_id", nullable = false)
    private Long userAId;
    @Column(name = "user_b_id", nullable = false)
    private Long userBId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getUserAId() { return userAId; }
    public void setUserAId(Long v) { this.userAId = v; }
    public Long getUserBId() { return userBId; }
    public void setUserBId(Long v) { this.userBId = v; }
    public Instant getCreatedAt() { return createdAt; }
}
