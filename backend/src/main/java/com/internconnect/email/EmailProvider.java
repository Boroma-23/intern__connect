package com.internconnect.email;

public interface EmailProvider {
    String name();

    SendResult send(OutgoingEmail email);

    record OutgoingEmail(String fromAddress, String fromName, String replyTo, String to,
                         String subject, String html, String text) {}

    /**
     * @param accepted  provider accepted the message for delivery
     * @param retryable failure is transient (network, 429, 5xx) and may be retried
     * @param skipped   provider intentionally did not send (log/dev provider)
     */
    record SendResult(boolean accepted, boolean retryable, boolean skipped, String messageId, String error) {
        public static SendResult ok(String id) { return new SendResult(true, false, false, id, null); }
        public static SendResult skippedResult() { return new SendResult(false, false, true, null, "Email provider disabled"); }
        public static SendResult transientFailure(String e) { return new SendResult(false, true, false, null, e); }
        public static SendResult rejected(String e) { return new SendResult(false, false, false, null, e); }
    }
}
