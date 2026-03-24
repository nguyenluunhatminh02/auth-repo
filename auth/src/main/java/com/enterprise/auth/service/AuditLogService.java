package com.enterprise.auth.service;

import com.enterprise.auth.entity.AuditLog;
import com.enterprise.auth.repository.AuditLogRepository;
import com.enterprise.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Service for logging audit events.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    /**
     * Log an audit event asynchronously.
     *
     * @param userId User ID (can be null for anonymous actions)
     * @param action Action type
     * @param details Event details
     * @param ipAddress Client IP address
     */
    @Async("taskExecutor")
    public void log(UUID userId, String action, String details, String ipAddress) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .userId(userId)
                    .action(action)
                    .details(details)
                    .ipAddress(ipAddress)
                    .build();
            
            auditLogRepository.save(auditLog);
            log.debug("Audit log: {} - {} - {}", action, userId, details);
        } catch (Exception e) {
            log.error("Failed to save audit log: {}", e.getMessage());
        }
    }

    /**
     * Log an audit event for the currently authenticated user.
     *
     * @param action Action type
     * @param details Event details
     * @param ipAddress Client IP address
     */
    @Async("taskExecutor")
    public void logCurrentUser(String action, String details, String ipAddress) {
        UUID userId = getCurrentUserId();
        log(userId, action, details, ipAddress);
    }

    /**
     * Log with resource information.
     *
     * @param userId User ID
     * @param action Action type
     * @param resourceType Resource type (e.g., "USER", "DEVICE")
     * @param resourceId Resource ID
     * @param details Event details
     * @param ipAddress Client IP address
     */
    @Async("taskExecutor")
    public void logWithResource(UUID userId, String action, String resourceType, 
                                 String resourceId, String details, String ipAddress) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .userId(userId)
                    .action(action)
                    .resourceType(resourceType)
                    .resourceId(resourceId)
                    .details(details)
                    .ipAddress(ipAddress)
                    .build();
            
            auditLogRepository.save(auditLog);
            log.debug("Audit log: {} - {} - {} - {}", action, resourceType, resourceId, details);
        } catch (Exception e) {
            log.error("Failed to save audit log: {}", e.getMessage());
        }
    }

    /**
     * Get the current authenticated user's ID.
     *
     * @return User ID or null if not authenticated
     */
    private UUID getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication != null && authentication.isAuthenticated() 
                && authentication.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) authentication.getPrincipal()).getId();
        }
        
        return null;
    }
}
