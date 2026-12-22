package com.internconnect.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    Optional<Subscription> findTopByUserIdAndStatusOrderByCreatedAtDesc(Long userId, String status);
    long countByStatusAndPlanIdNot(String status, Long freePlanId);
}
