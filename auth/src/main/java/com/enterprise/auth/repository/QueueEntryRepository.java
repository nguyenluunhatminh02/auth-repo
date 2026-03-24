package com.enterprise.auth.repository;

import com.enterprise.auth.entity.QueueEntry;
import com.enterprise.auth.entity.enums.QueueStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface QueueEntryRepository extends JpaRepository<QueueEntry, UUID> {

    Optional<QueueEntry> findByUserIdAndEventId(UUID userId, UUID eventId);

    Optional<QueueEntry> findByQueueToken(String queueToken);

    @Query("SELECT q FROM QueueEntry q WHERE q.event.id = :eventId AND q.status = :status ORDER BY q.position ASC")
    List<QueueEntry> findByEventIdAndStatusOrderByPosition(@Param("eventId") UUID eventId,
                                                            @Param("status") QueueStatus status);

    @Query("SELECT COUNT(q) FROM QueueEntry q WHERE q.event.id = :eventId AND q.status = :status AND q.position < :position")
    long countAheadInQueue(@Param("eventId") UUID eventId, @Param("status") QueueStatus status,
                           @Param("position") int position);

    @Query("SELECT COUNT(q) FROM QueueEntry q WHERE q.event.id = :eventId AND q.status = :status")
    long countByEventIdAndStatus(@Param("eventId") UUID eventId, @Param("status") QueueStatus status);

    @Query("SELECT MAX(q.position) FROM QueueEntry q WHERE q.event.id = :eventId")
    Optional<Integer> findMaxPositionByEventId(@Param("eventId") UUID eventId);

    @Modifying
    @Query("UPDATE QueueEntry q SET q.status = 'EXPIRED' WHERE q.status = 'ACTIVE' AND q.expiresAt < :now")
    int expireActiveEntries(@Param("now") Instant now);
}
