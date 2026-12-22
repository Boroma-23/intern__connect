package com.internconnect.subscription;

import com.internconnect.application.ApplicationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SubscriptionQuotaService {
    private final SubscriptionRepository subRepo;
    private final SubscriptionPlanRepository planRepo;
    private final ApplicationRepository appRepo;

    public SubscriptionQuotaService(SubscriptionRepository subRepo, SubscriptionPlanRepository planRepo,
                                    ApplicationRepository appRepo) {
        this.subRepo = subRepo;
        this.planRepo = planRepo;
        this.appRepo = appRepo;
    }

    public Map<String, Object> getUsage(Long userId) {
        SubscriptionPlan plan = resolveActivePlan(userId);
        Instant monthStart = ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).withDayOfMonth(1).toLocalDate()
                .atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
        long used = appRepo.countByStudentIdAndAppliedAtGreaterThanEqual(userId, monthStart);
        int limit = plan.getMonthlyLimit();
        boolean canApply = limit < 0 || used < limit;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("planCode", plan.getCode());
        m.put("planName", plan.getName());
        m.put("priceInr", plan.getPriceInr());
        m.put("monthlyLimit", limit);
        m.put("usedThisMonth", used);
        m.put("canApply", canApply);
        m.put("status", subRepo.findTopByUserIdAndStatusOrderByCreatedAtDesc(userId, "ACTIVE")
                .filter(s -> s.getEndsAt() != null && !Instant.now().isBefore(s.getEndsAt()))
                .map(s -> "EXPIRED").orElse("ACTIVE"));
        return m;
    }

    public SubscriptionPlan resolveActivePlan(Long userId) {
        return subRepo.findTopByUserIdAndStatusOrderByCreatedAtDesc(userId, "ACTIVE")
                .filter(s -> s.getEndsAt() == null || Instant.now().isBefore(s.getEndsAt()))
                .flatMap(s -> planRepo.findById(s.getPlanId()))
                .orElseGet(() -> planRepo.findByCodeIgnoreCase("FREE").orElseGet(() -> {
                    SubscriptionPlan fallback = new SubscriptionPlan();
                    fallback.setCode("FREE");
                    fallback.setName("Free");
                    fallback.setPriceInr(0);
                    fallback.setMonthlyLimit(1);
                    return fallback;
                }));
    }
}
