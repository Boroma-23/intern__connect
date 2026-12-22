package com.internconnect.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private Security security = new Security();
    private Razorpay razorpay = new Razorpay();
    private Mail mail = new Mail();
    private Storage storage = new Storage();

    public Cors getCors() { return cors; }
    public Jwt getJwt() { return jwt; }
    public Security getSecurity() { return security; }
    public Razorpay getRazorpay() { return razorpay; }
    public Mail getMail() { return mail; }
    public Storage getStorage() { return storage; }

    public static class Cors {
        private String allowedOrigins = "http://localhost:8080";
        public String getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(String allowedOrigins) { this.allowedOrigins = allowedOrigins; }
        public List<String> originList() {
            return Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
    }

    public static class Jwt {
        private String secret;
        private long accessTtlMinutes = 30;
        private long refreshTtlDays = 14;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getAccessTtlMinutes() { return accessTtlMinutes; }
        public void setAccessTtlMinutes(long v) { this.accessTtlMinutes = v; }
        public long getRefreshTtlDays() { return refreshTtlDays; }
        public void setRefreshTtlDays(long v) { this.refreshTtlDays = v; }
    }

    public static class Security {
        private int otpTtlMinutes = 10;
        private int otpResendCooldownSeconds = 60;
        private int otpMaxAttempts = 5;
        private int recoveryCooldownHours = 24;
        private boolean chromeOtpEnabled = true;
        private boolean mobileWindowEnforced = true;
        private String mobileWindowZone = "Asia/Kolkata";
        private int mobileWindowStartHour = 10;
        private int mobileWindowEndHour = 13;
        private int otpLength = 6;
        private int otpMaxPerHour = 5;
        private int otpMaxPerHourPerAccount = 10;
        private String otpPepper = "";
        public int getOtpLength() { return otpLength; }
        public void setOtpLength(int v) { this.otpLength = v; }
        public int getOtpMaxPerHour() { return otpMaxPerHour; }
        public void setOtpMaxPerHour(int v) { this.otpMaxPerHour = v; }
        public int getOtpMaxPerHourPerAccount() { return otpMaxPerHourPerAccount; }
        public void setOtpMaxPerHourPerAccount(int v) { this.otpMaxPerHourPerAccount = v; }
        public String getOtpPepper() { return otpPepper; }
        public void setOtpPepper(String v) { this.otpPepper = v; }
        public int getOtpTtlMinutes() { return otpTtlMinutes; }
        public void setOtpTtlMinutes(int v) { this.otpTtlMinutes = v; }
        public int getOtpResendCooldownSeconds() { return otpResendCooldownSeconds; }
        public void setOtpResendCooldownSeconds(int v) { this.otpResendCooldownSeconds = v; }
        public int getOtpMaxAttempts() { return otpMaxAttempts; }
        public void setOtpMaxAttempts(int v) { this.otpMaxAttempts = v; }
        public int getRecoveryCooldownHours() { return recoveryCooldownHours; }
        public void setRecoveryCooldownHours(int v) { this.recoveryCooldownHours = v; }
        public boolean isChromeOtpEnabled() { return chromeOtpEnabled; }
        public void setChromeOtpEnabled(boolean v) { this.chromeOtpEnabled = v; }
        public boolean isMobileWindowEnforced() { return mobileWindowEnforced; }
        public void setMobileWindowEnforced(boolean v) { this.mobileWindowEnforced = v; }
        public String getMobileWindowZone() { return mobileWindowZone; }
        public void setMobileWindowZone(String v) { this.mobileWindowZone = v; }
        public int getMobileWindowStartHour() { return mobileWindowStartHour; }
        public void setMobileWindowStartHour(int v) { this.mobileWindowStartHour = v; }
        public int getMobileWindowEndHour() { return mobileWindowEndHour; }
        public void setMobileWindowEndHour(int v) { this.mobileWindowEndHour = v; }
    }

    public static class Razorpay {
        private String keyId = "";
        private String keySecret = "";
        private String webhookSecret = "";
        private int resumeExportPricePaise = 5000;
        private String mode = "";
        private int orderReuseMinutes = 15;
        private int subscriptionDays = 30;
        private String apiBaseUrl = "https://api.razorpay.com/v1";
        public String getMode() { return mode; }
        public void setMode(String v) { this.mode = v; }
        public int getOrderReuseMinutes() { return orderReuseMinutes; }
        public void setOrderReuseMinutes(int v) { this.orderReuseMinutes = v; }
        public int getSubscriptionDays() { return subscriptionDays; }
        public void setSubscriptionDays(int v) { this.subscriptionDays = v; }
        public String getApiBaseUrl() { return apiBaseUrl; }
        public void setApiBaseUrl(String v) { this.apiBaseUrl = v; }
        /** "test" or "live", derived from the key prefix (rzp_test_ / rzp_live_). */
        public String effectiveMode() {
            if (keyId != null && keyId.startsWith("rzp_live_")) return "live";
            if (keyId != null && keyId.startsWith("rzp_test_")) return "test";
            return mode == null || mode.isBlank() ? "unconfigured" : mode;
        }
        public String getKeyId() { return keyId; }
        public void setKeyId(String v) { this.keyId = v; }
        public String getKeySecret() { return keySecret; }
        public void setKeySecret(String v) { this.keySecret = v; }
        public String getWebhookSecret() { return webhookSecret; }
        public void setWebhookSecret(String v) { this.webhookSecret = v; }
        public int getResumeExportPricePaise() { return resumeExportPricePaise; }
        public void setResumeExportPricePaise(int v) { this.resumeExportPricePaise = v; }
    }

    public static class Mail {
        private boolean enabled = false;
        private String from = "no-reply@internconnect.local";
        private String fromName = "InternConnect";
        private String replyTo = "";
        private String provider = "";
        private String resendApiKey = "";
        private String resendApiUrl = "https://api.resend.com/emails";
        private int maxAttempts = 3;
        private boolean allowUnsentOtp = false;
        private String appUrl = "http://localhost:3000";
        /** log | smtp | resend. Backward compatible: MAIL_ENABLED=true with no provider means smtp. */
        public String effectiveProvider() {
            if (provider != null && !provider.isBlank()) return provider.trim().toLowerCase();
            return enabled ? "smtp" : "log";
        }
        public String getFromName() { return fromName; }
        public void setFromName(String v) { this.fromName = v; }
        public String getReplyTo() { return replyTo; }
        public void setReplyTo(String v) { this.replyTo = v; }
        public String getProvider() { return provider; }
        public void setProvider(String v) { this.provider = v; }
        public String getResendApiKey() { return resendApiKey; }
        public void setResendApiKey(String v) { this.resendApiKey = v; }
        public String getResendApiUrl() { return resendApiUrl; }
        public void setResendApiUrl(String v) { this.resendApiUrl = v; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int v) { this.maxAttempts = v; }
        public boolean isAllowUnsentOtp() { return allowUnsentOtp; }
        public void setAllowUnsentOtp(boolean v) { this.allowUnsentOtp = v; }
        public String getAppUrl() { return appUrl; }
        public void setAppUrl(String v) { this.appUrl = v; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean v) { this.enabled = v; }
        public String getFrom() { return from; }
        public void setFrom(String v) { this.from = v; }
    }

    public static class Storage {
        private String uploadDir = "./uploads";
        public String getUploadDir() { return uploadDir; }
        public void setUploadDir(String v) { this.uploadDir = v; }
    }
}
