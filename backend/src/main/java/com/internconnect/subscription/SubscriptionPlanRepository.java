package com.internconnect.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Long> {
    List<SubscriptionPlan> findByActiveTrueOrderByPriceInrAsc();
    Optional<SubscriptionPlan> findByCodeIgnoreCase(String code);
}
