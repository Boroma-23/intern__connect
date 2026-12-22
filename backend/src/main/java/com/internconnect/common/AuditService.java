package com.internconnect.common;

import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditLogRepository repo;
    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    public void record(Long actorId, String actorEmail, String action, String entityType, String entityId, String ip, String details) {
        AuditLog log = new AuditLog();
        log.setActorUserId(actorId);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setIpAddress(ip);
        log.setDetails(details);
        repo.save(log);
    }
}
