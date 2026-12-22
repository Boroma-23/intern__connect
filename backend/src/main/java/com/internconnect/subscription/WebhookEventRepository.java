package com.internconnect.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {
    boolean existsByEventId(String eventId);

    @Modifying
    @Query(value = "insert into webhook_events (event_id, event_type, payload, processed_at) values (:eventId, :eventType, :payload, now()) on conflict (event_id) do nothing", nativeQuery = true)
    int claimEvent(@Param("eventId") String eventId, @Param("eventType") String eventType, @Param("payload") String payload);
}
