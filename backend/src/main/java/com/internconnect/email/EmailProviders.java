package com.internconnect.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.internconnect.config.AppProperties;
import com.internconnect.email.EmailProvider.SendResult;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves the configured provider (MAIL_PROVIDER = log | smtp | resend). */
@Component
public class EmailProviders {
    private static final Logger log = LoggerFactory.getLogger(EmailProviders.class);
    private final AppProperties props;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public EmailProviders(AppProperties props, ObjectProvider<JavaMailSender> mailSender, ObjectMapper mapper) {
        this.props = props;
        this.mailSender = mailSender;
        this.mapper = mapper;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public EmailProvider active() {
        return switch (props.getMail().effectiveProvider()) {
            case "resend" -> resend();
            case "smtp" -> smtp();
            default -> logOnly();
        };
    }

    EmailProvider logOnly() {
        return new EmailProvider() {
            public String name() { return "log"; }
            public SendResult send(OutgoingEmail e) {
                // Never log the body: it may contain OTP codes or other secrets.
                log.info("[MAIL-DISABLED] provider=log to={} subject=\"{}\" (body suppressed)", mask(e.to()), e.subject());
                return SendResult.skippedResult();
            }
        };
    }

    EmailProvider smtp() {
        return new EmailProvider() {
            public String name() { return "smtp"; }
            public SendResult send(OutgoingEmail e) {
                JavaMailSender sender = mailSender.getIfAvailable();
                if (sender == null) return SendResult.rejected("SMTP is not configured (spring.mail.host).");
                try {
                    MimeMessage msg = sender.createMimeMessage();
                    MimeMessageHelper helper = new MimeMessageHelper(msg, true, StandardCharsets.UTF_8.name());
                    helper.setFrom(new InternetAddress(e.fromAddress(), e.fromName(), StandardCharsets.UTF_8.name()));
                    if (e.replyTo() != null && !e.replyTo().isBlank()) helper.setReplyTo(e.replyTo());
                    helper.setTo(e.to());
                    helper.setSubject(e.subject());
                    helper.setText(e.text(), e.html());
                    sender.send(msg);
                    return SendResult.ok(msg.getMessageID());
                } catch (MailAuthenticationException | MailParseException ex) {
                    return SendResult.rejected(ex.getClass().getSimpleName());
                } catch (MailSendException ex) {
                    return SendResult.transientFailure("SMTP send failed");
                } catch (Exception ex) {
                    return SendResult.transientFailure(ex.getClass().getSimpleName());
                }
            }
        };
    }

    EmailProvider resend() {
        return new EmailProvider() {
            public String name() { return "resend"; }
            public SendResult send(OutgoingEmail e) {
                String key = props.getMail().getResendApiKey();
                if (key == null || key.isBlank()) return SendResult.rejected("RESEND_API_KEY is not configured.");
                try {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("from", e.fromName() + " <" + e.fromAddress() + ">");
                    body.put("to", List.of(e.to()));
                    body.put("subject", e.subject());
                    body.put("html", e.html());
                    body.put("text", e.text());
                    if (e.replyTo() != null && !e.replyTo().isBlank()) body.put("reply_to", e.replyTo());
                    HttpRequest req = HttpRequest.newBuilder(URI.create(props.getMail().getResendApiUrl()))
                            .header("Authorization", "Bearer " + key)
                            .header("Content-Type", "application/json")
                            .timeout(Duration.ofSeconds(10))
                            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                            .build();
                    HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                    return interpretResend(resp.statusCode(), resp.body());
                } catch (java.io.IOException ex) {
                    return SendResult.transientFailure("Resend unreachable");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return SendResult.transientFailure("Interrupted");
                }
            }
        };
    }

    SendResult interpretResend(int status, String body) {
        if (status >= 200 && status < 300) {
            try {
                String id = mapper.readTree(body).path("id").asText(null);
                return id == null || id.isBlank() ? SendResult.rejected("Resend returned no message id") : SendResult.ok(id);
            } catch (Exception ex) {
                return SendResult.rejected("Unparseable Resend response");
            }
        }
        String detail = "Resend HTTP " + status;
        try { detail += ": " + mapper.readTree(body).path("message").asText(""); } catch (Exception ignored) { }
        if (detail.length() > 400) detail = detail.substring(0, 400);
        return status == 429 || status >= 500 ? SendResult.transientFailure(detail) : SendResult.rejected(detail);
    }

    static String mask(String email) {
        if (email == null) return "";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.charAt(0) + "***" + email.substring(at);
    }
}
