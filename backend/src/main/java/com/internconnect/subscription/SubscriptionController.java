package com.internconnect.subscription;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {
    private final SubscriptionPlanRepository planRepo;
    private final PaymentRepository paymentRepo;
    private final SubscriptionQuotaService quotaService;
    private final RazorpayClientService razorpay;

    public SubscriptionController(SubscriptionPlanRepository planRepo, PaymentRepository paymentRepo,
                                  SubscriptionQuotaService quotaService, RazorpayClientService razorpay) {
        this.planRepo = planRepo;
        this.paymentRepo = paymentRepo;
        this.quotaService = quotaService;
        this.razorpay = razorpay;
    }

    public record OrderReq(@NotBlank String planCode) {}

    @GetMapping("/plans")
    public ApiResponse<List<SubscriptionPlan>> plans() {
        return ApiResponse.ok(planRepo.findByActiveTrueOrderByPriceInrAsc());
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me(@AuthenticationPrincipal AuthPrincipal p) {
        return ApiResponse.ok(quotaService.getUsage(p.userId()));
    }

    @PostMapping("/orders")
    @Transactional
    public ApiResponse<Map<String, Object>> createOrder(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody OrderReq req) {
        SubscriptionPlan plan = planRepo.findByCodeIgnoreCase(req.planCode().trim())
                .orElseThrow(() -> ApiException.notFound("Subscription plan not found."));
        if (plan.getPriceInr() <= 0) {
            throw ApiException.badRequest("The Free plan does not require a payment order.");
        }
        int amountPaise = plan.getPriceInr() * 100;
        String orderId = razorpay.createOrder(amountPaise, "INR", "sub-" + p.userId() + "-" + System.currentTimeMillis());

        Payment pay = new Payment();
        pay.setUserId(p.userId());
        pay.setPurpose("SUBSCRIPTION");
        pay.setReferenceCode(plan.getCode());
        pay.setAmountPaise(amountPaise);
        pay.setRazorpayOrderId(orderId);
        pay.setStatus("CREATED");
        pay = paymentRepo.save(pay);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("paymentId", pay.getId());
        out.put("razorpayOrderId", orderId);
        out.put("razorpayKeyId", razorpay.getKeyId());
        out.put("amountPaise", amountPaise);
        out.put("currency", "INR");
        out.put("planCode", plan.getCode());
        return ApiResponse.ok("Payment order created.", out);
    }
}
