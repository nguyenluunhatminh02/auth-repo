package com.enterprise.auth.repository;

import com.enterprise.auth.entity.Payment;
import com.enterprise.auth.entity.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByReservationId(UUID reservationId);

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    @Query("SELECT p FROM Payment p JOIN FETCH p.reservation WHERE p.user.id = :userId ORDER BY p.createdAt DESC")
    Page<Payment> findByUserIdWithReservation(@Param("userId") UUID userId, Pageable pageable);

    @Query("SELECT p FROM Payment p WHERE p.reservation.id = :reservationId AND p.status = :status")
    Optional<Payment> findByReservationIdAndStatus(@Param("reservationId") UUID reservationId,
                                                    @Param("status") PaymentStatus status);
}
