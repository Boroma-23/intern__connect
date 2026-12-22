package com.internconnect.email;

import com.internconnect.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Synchronous transactional email with retry for transient failures and a delivery log. */
@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private final EmailProviders providers;
    private final EmailDeliveryRepository deliveries;
    private final AppProperties props;

    public EmailService(EmailProviders providers, EmailDeliveryRepository deliveries, AppProperties props) {
        this.providers = providers;
        this.deliveries = deliveries;
        this.props = props;
    }

    public record DeliveryResult(boolean delivered, boolean skipped, String provider, String messageId, String error) {}

    // REQUIRES_NEW so the delivery record survives even when the caller rolls back after a failure.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public DeliveryResult send(EmailTemplate template, String to, String subjectOverride, Map<String, String> vars) {
        if (to == null || !to.contains("@")) {
            return new DeliveryResult(false, false, "none", null, "Invalid recipient");
        }
        AppProperties.Mail cfg = props.getMail();
        EmailRenderer.Rendered r = EmailRenderer.render(template, vars, cfg.getAppUrl());
        String subject = subjectOverride != null && !subjectOverride.isBlank()
                ? subjectOverride : EmailRenderer.fill(template.heading(), vars, false);
        subject = subject.replaceAll("[\\r\\n]", " ");
        if (subject.length() > 200) subject = subject.substring(0, 200);

        EmailProvider provider = providers.active();
        var outgoing = new EmailProvider.OutgoingEmail(cfg.getFrom(), cfg.getFromName(), cfg.getReplyTo(),
                to.trim(), subject, r.html(), r.text());

        int maxAttempts = Math.max(1, Math.min(5, cfg.getMaxAttempts()));
        EmailProvider.SendResult result = null;
        int attempts = 0;
        while (attempts < maxAttempts) {
            attempts++;
            result = provider.send(outgoing);
            if (result.accepted() || result.skipped() || !result.retryable()) break;
            sleepBackoff(attempts);
        }

        EmailDelivery d = new EmailDelivery();
        d.setRecipient(to.trim().toLowerCase());
        d.setTemplate(template.name());
        d.setSubject(subject);
        d.setProvider(provider.name());
        d.setAttempts(attempts);
        d.setProviderMessageId(result.messageId());
        d.setStatus(result.accepted() ? "SENT" : result.skipped() ? "SKIPPED" : "FAILED");
        d.setErrorMessage(result.error() == null ? null : truncate(result.error(), 500));
        deliveries.save(d);

        if (!result.accepted() && !result.skipped()) {
            log.warn("Email delivery failed provider={} template={} attempts={} error={}",
                    provider.name(), template, attempts, result.error());
        }
        return new DeliveryResult(result.accepted(), result.skipped(), provider.name(), result.messageId(), result.error());
    }

    private static void sleepBackoff(int attempt) {
        try {
            Thread.sleep(Math.min(4000L, 400L * (1L << (attempt - 1))));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String truncate(String s, int n) { return s.length() > n ? s.substring(0, n) : s; }
}
