package com.internconnect.subscription;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.AuditService;
import com.internconnect.common.PageResponse;
import com.internconnect.common.CryptoUtil;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.notification.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentRepository paymentRepo;
    private final SubscriptionPlanRepository planRepo;
    private final SubscriptionRepository subRepo;
    private final WebhookEventRepository webhookRepo;
    private final RazorpayClientService razorpay;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ObjectMapper mapper;

    public PaymentController(PaymentRepository paymentRepo, SubscriptionPlanRepository planRepo,
                             SubscriptionRepository subRepo, WebhookEventRepository webhookRepo,
                             RazorpayClientService razorpay, NotificationService notifications,
                             AuditService audit, ObjectMapper mapper) {
        this.paymentRepo = paymentRepo;
        this.planRepo = planRepo;
        this.subRepo = subRepo;
        this.webhookRepo = webhookRepo;
        this.razorpay = razorpay;
        this.notifications = notifications;
        this.audit = audit;
        this.mapper = mapper;
    }

    public record VerifyReq(
            @NotBlank String razorpay_order_id,
            @NotBlank String razorpay_payment_id,
            @NotBlank String razorpay_signature
    ) {}

    @GetMapping("/history")
    public ApiResponse<PageResponse<Payment>> history(@AuthenticationPrincipal AuthPrincipal p,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.from(
                paymentRepo.findByUserIdOrderByCreatedAtDesc(p.userId(), PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))));
    }

    @PostMapping("/verify")
    @Transactional
    public ApiResponse<Payment> verify(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody VerifyReq req) {
        Payment pay = paymentRepo.findLockedByRazorpayOrderId(req.razorpay_order_id())
                .orElseThrow(() -> ApiException.notFound("Payment order not found."));
        if (!pay.getUserId().equals(p.userId())) throw ApiException.forbidden("Access denied.");

        if (!razorpay.verifyPaymentSignature(req.razorpay_order_id(), req.razorpay_payment_id(), req.razorpay_signature())) {
            // Do not mutate the order on untrusted client input; otherwise a forged request can deny service.
            throw ApiException.unauthorized("Payment signature verification failed.");
        }

        if (!razorpay.verifyCapturedPayment(req.razorpay_payment_id(), pay.getRazorpayOrderId(),
                pay.getAmountPaise(), pay.getCurrency())) {
            throw ApiException.conflict("Razorpay has not confirmed a captured payment matching this order and amount.");
        }
        captureAndActivate(pay, req.razorpay_payment_id(), req.razorpay_signature());
        audit.record(p.userId(), p.email(), "PAYMENT_VERIFIED", "PAYMENT", String.valueOf(pay.getId()), null,
                "Purpose=" + pay.getPurpose() + " Order=" + pay.getRazorpayOrderId());
        return ApiResponse.ok("Payment verified.", pay);
    }

    @PostMapping("/webhook")
    @Transactional
    public ApiResponse<Map<String, Object>> webhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String sig,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId
    ) throws Exception {
        if (!razorpay.verifyWebhookSignature(rawPayload, sig)) {
            throw ApiException.unauthorized("Invalid webhook signature.");
        }
        String evtId = eventId != null && !eventId.isBlank() ? eventId : CryptoUtil.sha256Hex(rawPayload);
        JsonNode root = mapper.readTree(rawPayload);
        String eventType = root.path("event").asText("unknown");
        if (webhookRepo.claimEvent(evtId, eventType, rawPayload) == 0) {
            return ApiResponse.ok(Map.of("duplicate", true));
        }

        JsonNode entity = root.path("payload").path("payment").path("entity");
        String orderId = entity.path("order_id").asText(null);
        String paymentId = entity.path("id").asText(null);

        if (orderId != null) {
            paymentRepo.findLockedByRazorpayOrderId(orderId).ifPresent(pay -> {
                if ("payment.captured".equals(eventType)
                        && paymentId != null && !paymentId.isBlank()
                        && "captured".equalsIgnoreCase(entity.path("status").asText())
                        && entity.path("amount").asInt(-1) == pay.getAmountPaise()
                        && pay.getCurrency().equalsIgnoreCase(entity.path("currency").asText())) {
                    captureAndActivate(pay, paymentId, sig);
                } else if ("payment.failed".equals(eventType) && !"CAPTURED".equals(pay.getStatus())) {
                    pay.setStatus("FAILED");
                    pay.setFailureReason(entity.path("error_description").asText("Payment failed"));
                    paymentRepo.save(pay);
                }
            });
        }
        return ApiResponse.ok(Map.of("processed", true));
    }

    private void captureAndActivate(Payment pay, String paymentId, String sig) {
        if ("CAPTURED".equals(pay.getStatus())) return; // idempotent
        pay.setStatus("CAPTURED");
        pay.setRazorpayPaymentId(paymentId);
        pay.setRazorpaySignature(sig);
        pay.setInvoiceNumber("INV-" + Instant.now().getEpochSecond() + "-" + pay.getId());
        paymentRepo.save(pay);

        if ("SUBSCRIPTION".equals(pay.getPurpose()) && pay.getReferenceCode() != null) {
            planRepo.findByCodeIgnoreCase(pay.getReferenceCode()).ifPresent(plan -> {
                subRepo.findTopByUserIdAndStatusOrderByCreatedAtDesc(pay.getUserId(), "ACTIVE")
                        .ifPresent(prev -> { prev.setStatus("CANCELLED"); subRepo.save(prev); });
                Subscription next = new Subscription();
                next.setUserId(pay.getUserId());
                next.setPlanId(plan.getId());
                next.setStatus("ACTIVE");
                next.setStartsAt(Instant.now());
                next.setEndsAt(Instant.now().plus(30, ChronoUnit.DAYS));
                subRepo.save(next);
                notifications.notify(pay.getUserId(), "SUBSCRIPTION", "Subscription Activated",
                        "Your " + plan.getName() + " plan is now active for 30 days.");
            });
        } else {
            notifications.notify(pay.getUserId(), "PAYMENT", "Payment Verified",
                    "Your resume PDF export payment has been verified.");
        }
    }
}
