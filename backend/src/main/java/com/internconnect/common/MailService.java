package com.internconnect.common;

import com.internconnect.email.EmailService;
import com.internconnect.email.EmailTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Asynchronous, fire-and-forget facade for non-critical notification emails.
 * Flows that must not report success unless the email was accepted (OTP) call EmailService directly.
 */
@Service
public class MailService {
    private final EmailService emailService;

    public MailService(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async
    public void sendEmail(String to, String subject, String body) {
        emailService.send(EmailTemplate.GENERIC, to, subject, Map.of("title", subject, "message", body == null ? "" : body));
    }

    @Async
    public void sendTemplate(EmailTemplate template, String to, Map<String, String> vars) {
        emailService.send(template, to, null, vars);
    }
}
