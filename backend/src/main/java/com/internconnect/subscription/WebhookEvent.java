package com.internconnect.subscription;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "webhook_events")
public class WebhookEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "event_id", nullable = false, unique = true, length = 120)
    private String eventId;
    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;
    private String payload;
    @Column(name = "processed_at", nullable = false)
    private Instant processedAt = Instant.now();

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public void setEventId(String v) { this.eventId = v; }
    public String getEventType() { return eventType; }
    public void setEventType(String v) { this.eventType = v; }
    public String getPayload() { return payload; }
    public void setPayload(String v) { this.payload = v; }
}
