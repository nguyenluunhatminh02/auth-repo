package com.enterprise.auth.repository;

import com.enterprise.auth.entity.Seat;
import com.enterprise.auth.entity.enums.SeatStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SeatRepository extends JpaRepository<Seat, UUID> {

    @Query("SELECT s FROM Seat s LEFT JOIN FETCH s.tier WHERE s.event.id = :eventId ORDER BY s.section, s.rowName, s.seatNumber")
    List<Seat> findByEventId(@Param("eventId") UUID eventId);

    @Query("SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.status = :status")
    List<Seat> findByEventIdAndStatus(@Param("eventId") UUID eventId, @Param("status") SeatStatus status);

    @Query("SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.section = :section AND s.status = :status ORDER BY s.rowName, s.seatNumber")
    List<Seat> findByEventIdAndSectionAndStatus(@Param("eventId") UUID eventId,
                                                 @Param("section") String section,
                                                 @Param("status") SeatStatus status);

    @Query("SELECT s FROM Seat s WHERE s.event.id = :eventId ORDER BY s.section, s.rowName, s.seatNumber")
    List<Seat> findAllByEventId(@Param("eventId") UUID eventId);

    /**
     * Pessimistic write lock on specific seats by ID and eventId (assigned seating).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.id IN :seatIds AND s.status = 'AVAILABLE'")
    List<Seat> findAvailableSeatsForUpdate(@Param("eventId") UUID eventId, @Param("seatIds") List<UUID> seatIds);

    /**
     * Pessimistic write lock to grab N available seats from a tier (general admission).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(value = "SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.tier.id = :tierId AND s.status = 'AVAILABLE' ORDER BY s.section, s.rowName, s.seatNumber")
    List<Seat> findAvailableSeatsForUpdate(@Param("eventId") UUID eventId,
                                           @Param("tierId") UUID tierId,
                                           Pageable pageable);

    @Modifying
    @Query("UPDATE Seat s SET s.status = :status WHERE s.id IN :seatIds")
    int updateSeatStatus(@Param("seatIds") List<UUID> seatIds, @Param("status") SeatStatus status);

    @Query("SELECT COUNT(s) FROM Seat s WHERE s.event.id = :eventId AND s.status = :status")
    long countByEventIdAndStatus(@Param("eventId") UUID eventId, @Param("status") SeatStatus status);

    @Query("SELECT DISTINCT s.section FROM Seat s WHERE s.event.id = :eventId ORDER BY s.section")
    List<String> findSectionsByEventId(@Param("eventId") UUID eventId);
}
