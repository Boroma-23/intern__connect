package com.internconnect.notification;

import com.internconnect.common.MailService;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final NotificationRepository repo;
    private final MailService mailService;

    public NotificationService(NotificationRepository repo, MailService mailService) {
        this.repo = repo;
        this.mailService = mailService;
    }

    public Notification notify(Long userId, String type, String title, String message) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        return repo.save(n);
    }

    public void notifyAndEmail(Long userId, String email, String type, String title, String message) {
        notify(userId, type, title, message);
        if (email != null && !email.isBlank()) {
            mailService.sendEmail(email, "InternConnect: " + title, message);
        }
    }
}
