package com.cruiseline.common.audit;

import com.cruiseline.config.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Records audit-log entries for sensitive actions within this service.
 * The acting user id is taken from the JWT-derived principal in the
 * SecurityContext.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public void record(String action, String entityType) {
        Long userId = currentUserId();
        auditLogRepository.save(AuditLog.builder()
                .userId(userId)
                .action(action)
                .entityType(entityType)
                .build());
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            return up.getUserId();
        }
        return null;
    }

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }
}
