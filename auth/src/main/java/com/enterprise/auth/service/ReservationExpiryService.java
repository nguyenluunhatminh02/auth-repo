package com.enterprise.auth.service;

import com.enterprise.auth.config.TicketProperties;
import com.enterprise.auth.entity.Reservation;
import com.enterprise.auth.entity.enums.ReservationStatus;
import com.enterprise.auth.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Scheduled service that expires pending reservations whose time has run out.
 * Releases seats back to availability pool.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationExpiryService {

    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;

    /**
     * Runs periodically to find and release expired reservations.
     */
    @Scheduled(fixedDelayString = "${ticket.reservation.cleanup-interval-ms:30000}")
    @Transactional
    public void expireReservations() {
        List<Reservation> expired = reservationRepository.findExpiredReservations(
                ReservationStatus.PENDING, Instant.now());

        if (expired.isEmpty()) return;

        log.info("Found {} expired reservations to release", expired.size());

        for (Reservation reservation : expired) {
            try {
                reservationService.releaseReservation(reservation, ReservationStatus.EXPIRED);
                log.debug("Expired reservation {}", reservation.getId());
            } catch (Exception e) {
                log.error("Failed to expire reservation {}: {}", reservation.getId(), e.getMessage());
            }
        }
    }
}
