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
