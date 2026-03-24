package com.enterprise.auth.repository;

import com.enterprise.auth.entity.BookingAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface BookingAuditLogRepository extends JpaRepository<BookingAuditLog, UUID> {

    Page<BookingAuditLog> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<BookingAuditLog> findByEventIdOrderByCreatedAtDesc(UUID eventId, Pageable pageable);
}
