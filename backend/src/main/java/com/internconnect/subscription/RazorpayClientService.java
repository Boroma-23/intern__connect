package com.internconnect.subscription;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.internconnect.common.ApiException;
import com.internconnect.common.CryptoUtil;
import com.internconnect.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Service
public class RazorpayClientService {
    private final AppProperties props;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();

    public RazorpayClientService(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public boolean isConfigured() {
        return !props.getRazorpay().getKeyId().isBlank() && !props.getRazorpay().getKeySecret().isBlank();
    }

    public String getKeyId() {
        return props.getRazorpay().getKeyId();
    }

    public String createOrder(int amountPaise, String currency, String receipt) {
        if (!isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RAZORPAY_NOT_CONFIGURED",
                    "Razorpay credentials are not configured on the server. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }
        try {
            String auth = Base64.getEncoder().encodeToString(
                    (props.getRazorpay().getKeyId() + ":" + props.getRazorpay().getKeySecret()).getBytes(StandardCharsets.UTF_8));
            String json = mapper.writeValueAsString(Map.of(
                    "amount", amountPaise,
                    "currency", currency,
                    "receipt", receipt
            ));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.razorpay.com/v1/orders"))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .timeout(java.time.Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "RAZORPAY_ERROR", "Razorpay order creation failed.");
            }
            JsonNode node = mapper.readTree(resp.body());
            return node.get("id").asText();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "RAZORPAY_ERROR", "Unable to reach Razorpay API.");
        }
    }

    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
        if (!isConfigured() || orderId == null || paymentId == null || signature == null) return false;
        String expected = CryptoUtil.hmacSha256Hex(props.getRazorpay().getKeySecret(), orderId + "|" + paymentId);
        return CryptoUtil.constantTimeEquals(expected, signature);
    }

    public boolean verifyCapturedPayment(String paymentId, String expectedOrderId, int expectedAmountPaise, String expectedCurrency) {
        if (!isConfigured() || paymentId == null || paymentId.isBlank()) return false;
        try {
            String auth = Base64.getEncoder().encodeToString(
                    (props.getRazorpay().getKeyId() + ":" + props.getRazorpay().getKeySecret()).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.razorpay.com/v1/payments/" + paymentId))
                    .header("Authorization", "Basic " + auth)
                    .timeout(java.time.Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) return false;
            JsonNode payment = mapper.readTree(resp.body());
            return "captured".equalsIgnoreCase(payment.path("status").asText())
                    && expectedOrderId.equals(payment.path("order_id").asText())
                    && expectedAmountPaise == payment.path("amount").asInt(-1)
                    && expectedCurrency.equalsIgnoreCase(payment.path("currency").asText());
        } catch (Exception e) {
            return false;
        }
    }

    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        String secret = props.getRazorpay().getWebhookSecret();
        if (secret == null || secret.isBlank() || signatureHeader == null) return false;
        String expected = CryptoUtil.hmacSha256Hex(secret, rawBody);
        return CryptoUtil.constantTimeEquals(expected, signatureHeader);
    }
}
