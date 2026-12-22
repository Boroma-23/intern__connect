package com.internconnect.email;

/**
 * Transactional email templates. Placeholders use {{name}} and are HTML-escaped when rendered.
 * The special placeholder {{code}} is additionally rendered as a prominent one-time-code block.
 */
public enum EmailTemplate {
    GENERIC("{{title}}", "{{message}}", null),
    STUDENT_WELCOME("Welcome to InternConnect, {{name}}",
            "Your student account is ready. Complete your profile and resume to start applying for internships that match your skills.",
            "Complete your profile"),
    RECRUITER_WELCOME("Welcome to InternConnect, {{name}}",
            "Your recruiter account is ready. Set up your company profile and post your first internship to start receiving applications.",
            "Open recruiter dashboard"),
    EMAIL_VERIFICATION("Verify your email address",
            "Use the code below to verify your email address. It expires in {{ttlMinutes}} minutes.", null),
    OTP_CODE("Your verification code",
            "Use the code below to {{purpose}}. It expires in {{ttlMinutes}} minutes. Never share this code with anyone.", null),
    PASSWORD_RECOVERY("Reset your password",
            "We received a request to reset your password. Use the code below to continue. It expires in {{ttlMinutes}} minutes. If you did not request this, you can ignore this email; your password will not change.", null),
    PASSWORD_CHANGED("Your password was changed",
            "The password for your InternConnect account was changed on {{when}}. All other sessions were signed out. If this was not you, reset your password immediately and contact support.",
            "Review account security"),
    SECURITY_ALERT("Security alert: {{title}}", "{{message}}", "Review account security"),
    APPLICATION_CONFIRMATION("Application submitted: {{internship}}",
            "Your application for {{internship}} at {{company}} was submitted successfully. We will email you when the recruiter updates its status.",
            "Track your applications"),
    RECRUITER_NEW_APPLICATION("New application for {{internship}}",
            "{{candidate}} applied for {{internship}}. Review the application from your recruiter dashboard.",
            "Review applications"),
    APPLICATION_STATUS_UPDATE("Application update: {{internship}}",
            "The status of your application for {{internship}} at {{company}} changed to {{status}}.",
            "View application"),
    SUBSCRIPTION_ACTIVATED("Your {{plan}} plan is active",
            "Your {{plan}} subscription is active until {{endsAt}}. Thank you for upgrading.", "View subscription"),
    PAYMENT_SUCCESS("Payment received: {{amount}}",
            "We received your payment of {{amount}} for {{description}}. Invoice number: {{invoice}}. You can download the invoice from your payment history.",
            "View payment history"),
    PAYMENT_FAILED("Payment failed",
            "Your payment of {{amount}} for {{description}} could not be completed. Reason: {{reason}}. No money was captured; if your account was debited, the bank will reverse it automatically.",
            "Try again"),
    SUBSCRIPTION_EXPIRED("Your {{plan}} plan has expired",
            "Your {{plan}} subscription expired on {{endsAt}}. Your account has moved to the Free plan. Renew any time to restore your benefits.",
            "Renew subscription");

    private final String heading;
    private final String body;
    private final String ctaLabel;

    EmailTemplate(String heading, String body, String ctaLabel) {
        this.heading = heading;
        this.body = body;
        this.ctaLabel = ctaLabel;
    }

    public String heading() { return heading; }
    public String body() { return body; }
    public String ctaLabel() { return ctaLabel; }
}
