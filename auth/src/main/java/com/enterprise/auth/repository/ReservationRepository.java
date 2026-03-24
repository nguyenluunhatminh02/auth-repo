package com.enterprise.auth.repository;

import com.enterprise.auth.entity.Reservation;
import com.enterprise.auth.entity.enums.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    @Query("SELECT r FROM Reservation r JOIN FETCH r.event JOIN FETCH r.user LEFT JOIN FETCH r.items i LEFT JOIN FETCH i.seat LEFT JOIN FETCH i.tier WHERE r.id = :id")
    Optional<Reservation> findByIdWithDetails(@Param("id") UUID id);

    @Query("SELECT r FROM Reservation r JOIN FETCH r.event e JOIN FETCH e.venue WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    Page<Reservation> findByUserIdWithEvent(@Param("userId") UUID userId, Pageable pageable);

    Page<Reservation> findByUserId(UUID userId, Pageable pageable);

    @Query("SELECT r FROM Reservation r WHERE r.status = :status AND r.expiresAt < :now")
    List<Reservation> findExpiredReservations(@Param("status") ReservationStatus status,
                                               @Param("now") Instant now);

    @Query("SELECT COUNT(r) FROM Reservation r WHERE r.user.id = :userId AND r.event.id = :eventId AND r.status IN :statuses")
    long countByUserIdAndEventIdAndStatusIn(@Param("userId") UUID userId,
                                            @Param("eventId") UUID eventId,
                                            @Param("statuses") List<ReservationStatus> statuses);

    @Query("SELECT COALESCE(SUM(r.ticketCount), 0) FROM Reservation r WHERE r.user.id = :userId " +
            "AND r.event.id = :eventId AND r.status IN :statuses")
    int sumTicketCountByUserAndEvent(@Param("userId") UUID userId,
                                     @Param("eventId") UUID eventId,
                                     @Param("statuses") List<ReservationStatus> statuses);
}
