package com.enterprise.auth.repository;

import com.enterprise.auth.entity.Event;
import com.enterprise.auth.entity.enums.EventCategory;
import com.enterprise.auth.entity.enums.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public interface EventRepository extends JpaRepository<Event, UUID> {

    @Query("SELECT e FROM Event e JOIN FETCH e.venue LEFT JOIN FETCH e.ticketTiers WHERE e.id = :id")
    Optional<Event> findByIdWithDetails(@Param("id") UUID id);

    @Query("SELECT e FROM Event e JOIN FETCH e.venue WHERE e.status IN :statuses ORDER BY e.eventDate ASC")
    Page<Event> findByStatusIn(@Param("statuses") List<EventStatus> statuses, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN FETCH e.venue WHERE e.status IN :statuses " +
            "AND e.category = :category ORDER BY e.eventDate ASC")
    Page<Event> findByStatusInAndCategory(@Param("statuses") List<EventStatus> statuses,
                                          @Param("category") EventCategory category, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN FETCH e.venue WHERE e.status IN :statuses " +
            "AND (LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(e.artistName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(e.description) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "ORDER BY e.eventDate ASC")
    Page<Event> searchEvents(@Param("query") String query,
                             @Param("statuses") List<EventStatus> statuses, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN FETCH e.venue WHERE e.status IN :statuses " +
            "AND e.eventDate BETWEEN :startDate AND :endDate ORDER BY e.eventDate ASC")
    Page<Event> findByStatusInAndDateRange(@Param("statuses") List<EventStatus> statuses,
                                            @Param("startDate") Instant startDate,
                                            @Param("endDate") Instant endDate, Pageable pageable);

    @Modifying
    @Query("UPDATE Event e SET e.availableTickets = e.availableTickets - :count WHERE e.id = :eventId AND e.availableTickets >= :count")
    int decrementAvailableTickets(@Param("eventId") UUID eventId, @Param("count") int count);

    @Modifying
    @Query("UPDATE Event e SET e.availableTickets = e.availableTickets + :count WHERE e.id = :eventId")
    int incrementAvailableTickets(@Param("eventId") UUID eventId, @Param("count") int count);

    @Modifying
    @Query("UPDATE Event e SET e.status = :status WHERE e.id = :eventId")
    int updateStatus(@Param("eventId") UUID eventId, @Param("status") EventStatus status);

    List<Event> findByCreatedById(UUID userId);
}
