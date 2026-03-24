package com.enterprise.auth.repository;

import com.enterprise.auth.entity.ReservationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReservationItemRepository extends JpaRepository<ReservationItem, UUID> {

    List<ReservationItem> findByReservationId(UUID reservationId);

    @Query("SELECT ri FROM ReservationItem ri JOIN FETCH ri.tier LEFT JOIN FETCH ri.seat WHERE ri.reservation.id = :reservationId")
    List<ReservationItem> findByReservationIdWithDetails(@Param("reservationId") UUID reservationId);
}
