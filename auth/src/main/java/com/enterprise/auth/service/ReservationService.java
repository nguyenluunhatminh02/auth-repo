package com.enterprise.auth.service;

import com.enterprise.auth.config.KafkaConfig;
import com.enterprise.auth.config.TicketProperties;
import com.enterprise.auth.dto.request.ReserveTicketsRequest;
import com.enterprise.auth.dto.response.ReservationResponse;
import com.enterprise.auth.entity.*;
import com.enterprise.auth.entity.enums.*;
import com.enterprise.auth.exception.BookingException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Core reservation service handling the critical ticket booking flow:
 * 1. Validate user eligibility
 * 2. Acquire distributed lock on requested seats
 * 3. Reserve seats atomically (DB pessimistic lock + optimistic version check)
 * 4. Create reservation with expiration timer
 * 5. Broadcast seat availability changes via WebSocket
 * 6. Publish reservation event to Kafka
 *
 * Designed for high concurrency — prevents double-booking and overselling.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationItemRepository reservationItemRepository;
    private final SeatRepository seatRepository;
    private final EventRepository eventRepository;
    private final TicketTierRepository ticketTierRepository;
    private final RedissonClient redissonClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final SeatAvailabilityService seatAvailabilityService;
    private final BookingAuditLogRepository auditLogRepository;
    private final TicketProperties ticketProperties;

    // ── Reserve Tickets (Critical Path) ─────────────────────────────────

    /**
     * Reserve tickets for a user. This is the critical high-concurrency path.
     * Uses Redisson distributed lock + DB pessimistic write lock for safety.
     */
    @Transactional
    public ReservationResponse reserveTickets(ReserveTicketsRequest request, User user, String ipAddress) {
        UUID eventId = request.getEventId();
        UUID tierId = request.getTierId();
        int maxSeats = ticketProperties.getReservation().getMaxSeatsPerReservation();

        // 1. Validate event is on sale
        Event event = eventRepository.findByIdWithDetails(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));
        if (event.getStatus() != EventStatus.ON_SALE) {
            throw new BookingException("Event is not currently on sale", HttpStatus.BAD_REQUEST);
        }

        // 2. Validate user hasn't exceeded per-user limit
        long existingCount = reservationRepository.sumTicketCountByUserAndEvent(
                user.getId(), eventId,
                List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED));
        int maxPerUser = event.getMaxTicketsPerUser() != null ? event.getMaxTicketsPerUser() : maxSeats;

        int requestedCount = (request.getSeatIds() != null && !request.getSeatIds().isEmpty())
                ? request.getSeatIds().size()
                : (request.getQuantity() != null ? request.getQuantity() : 1);

        if (existingCount + requestedCount > maxPerUser) {
            throw new BookingException(
                    String.format("Ticket limit exceeded. You have %d, max is %d", existingCount, maxPerUser),
                    HttpStatus.CONFLICT, "TICKET_LIMIT_EXCEEDED");
        }

        if (requestedCount > maxSeats) {
            throw new BookingException("Cannot reserve more than " + maxSeats + " seats at once", HttpStatus.BAD_REQUEST);
        }

        // 3. Acquire distributed lock keyed by event + tier to serialize seat access
        String lockKey = "lock:reservation:" + eventId + ":" + tierId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            boolean acquired = lock.tryLock(
                    ticketProperties.getReservation().getLockTimeoutSeconds(), TimeUnit.SECONDS);
            if (!acquired) {
                throw new BookingException("High demand — please try again in a moment",
                        HttpStatus.TOO_MANY_REQUESTS, "LOCK_TIMEOUT");
            }

            List<Seat> seatsToReserve;

            if (request.getSeatIds() != null && !request.getSeatIds().isEmpty()) {
                // Assigned seating: lock specific seats with pessimistic write lock
                seatsToReserve = seatRepository.findAvailableSeatsForUpdate(
                        eventId, request.getSeatIds());
                if (seatsToReserve.size() != request.getSeatIds().size()) {
                    throw new BookingException("One or more selected seats are no longer available",
                            HttpStatus.CONFLICT, "SEATS_UNAVAILABLE");
                }
            } else {
                // General admission: grab N available seats from the tier
                TicketTier tier = ticketTierRepository.findById(tierId)
                        .orElseThrow(() -> new ResourceNotFoundException("TicketTier", "id", tierId));
                seatsToReserve = seatRepository.findAvailableSeatsForUpdate(eventId, tierId, PageRequest.of(0, requestedCount));
                if (seatsToReserve.size() < requestedCount) {
                    throw new BookingException("Not enough seats available in this tier",
                            HttpStatus.CONFLICT, "INSUFFICIENT_SEATS");
                }
            }

            // 4. Update seat status to RESERVED
            List<UUID> seatIds = seatsToReserve.stream().map(Seat::getId).collect(Collectors.toList());
            seatRepository.updateSeatStatus(seatIds, SeatStatus.RESERVED);

            // 5. Decrement tier and event availability atomically
            TicketTier tier = seatsToReserve.get(0).getTier();
            int tierUpdated = ticketTierRepository.decrementAvailableQuantity(
                    tier.getId(), requestedCount, tier.getVersion());
            if (tierUpdated == 0) {
                // Rollback seat status before throwing
                seatRepository.updateSeatStatus(seatIds, SeatStatus.AVAILABLE);
                throw new BookingException("Concurrent booking conflict — please retry",
                        HttpStatus.CONFLICT, "OPTIMISTIC_LOCK_FAILURE");
            }
            int eventUpdated = eventRepository.decrementAvailableTickets(eventId, requestedCount);
            if (eventUpdated == 0) {
                // Rollback: restore tier quantity and seat status
                ticketTierRepository.incrementAvailableQuantity(tier.getId(), requestedCount);
                seatRepository.updateSeatStatus(seatIds, SeatStatus.AVAILABLE);
                throw new BookingException("Not enough tickets available for this event",
                        HttpStatus.CONFLICT, "INSUFFICIENT_TICKETS");
            }

            // 6. Calculate total and create reservation
            BigDecimal total = seatsToReserve.stream()
                    .map(Seat::getEffectivePrice)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Instant expiresAt = Instant.now().plusSeconds(
                    ticketProperties.getReservation().getExpirationSeconds());

            Reservation reservation = Reservation.builder()
                    .user(user)
                    .event(event)
                    .status(ReservationStatus.PENDING)
                    .totalAmount(total)
                    .currency(tier.getCurrency())
                    .ticketCount(requestedCount)
                    .expiresAt(expiresAt)
                    .build();
            reservation = reservationRepository.save(reservation);

            // 7. Create reservation items
            for (Seat seat : seatsToReserve) {
                ReservationItem item = ReservationItem.builder()
                        .reservation(reservation)
                        .seat(seat)
                        .tier(seat.getTier())
                        .priceAtBooking(seat.getEffectivePrice())
                        .status(ReservationStatus.PENDING.name())
                        .build();
                reservation.addItem(item);
            }
            reservation = reservationRepository.save(reservation);

            // 8. Broadcast availability change
            seatAvailabilityService.onSeatStatusChanged(eventId, seatIds, SeatStatus.RESERVED);

            // 9. Publish Kafka event for async processing (notifications, audit)
            Map<String, Object> kafkaMessage = Map.of(
                    "reservationId", reservation.getId().toString(),
                    "userId", user.getId().toString(),
                    "eventId", eventId.toString(),
                    "ticketCount", requestedCount,
                    "totalAmount", total.toString(),
                    "expiresAt", expiresAt.toString(),
                    "action", "CREATED"
            );
            kafkaTemplate.send(KafkaConfig.TOPIC_RESERVATION, eventId.toString(), kafkaMessage);

            // 10. Audit log
            auditLog(user, event, "RESERVATION_CREATED", "Reservation", reservation.getId(),
                    requestedCount + " tickets, total " + total, ipAddress, true);

            log.info("Reservation {} created: {} tickets for event {} by user {}",
                    reservation.getId(), requestedCount, eventId, user.getId());

            return mapToResponse(reservation);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BookingException("Reservation interrupted", HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    // ── Cancel Reservation ──────────────────────────────────────────────

    @Transactional
    public ReservationResponse cancelReservation(UUID reservationId, User user, String ipAddress) {
        Reservation reservation = reservationRepository.findByIdWithDetails(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", "id", reservationId));

        if (!reservation.getUser().getId().equals(user.getId())) {
            throw new BookingException("Not authorized to cancel this reservation", HttpStatus.FORBIDDEN);
        }
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new BookingException("Only PENDING reservations can be cancelled", HttpStatus.BAD_REQUEST);
        }

        releaseReservation(reservation);

        auditLog(user, reservation.getEvent(), "RESERVATION_CANCELLED", "Reservation",
                reservationId, "User cancelled", ipAddress, true);

        return mapToResponse(reservation);
    }

    // ── Get User Reservations ───────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ReservationResponse> getUserReservations(UUID userId) {
        return reservationRepository.findByUserIdWithEvent(userId, Pageable.unpaged()).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservation(UUID reservationId, UUID userId) {
        Reservation reservation = reservationRepository.findByIdWithDetails(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", "id", reservationId));
        if (!reservation.getUser().getId().equals(userId)) {
            throw new BookingException("Not authorized", HttpStatus.FORBIDDEN);
        }
        return mapToResponse(reservation);
    }

    // ── Release Expired Reservations ────────────────────────────────────

    /**
     * Called by scheduler to release seats from expired pending reservations.
     */
    @Transactional
    public void releaseReservation(Reservation reservation) {
        releaseReservation(reservation, ReservationStatus.CANCELLED);
    }

    /**
     * Release a reservation with a specific target status (CANCELLED or EXPIRED).
     */
    @Transactional
    public void releaseReservation(Reservation reservation, ReservationStatus targetStatus) {
        UUID eventId = reservation.getEvent().getId();

        // Release seats back to AVAILABLE
        List<UUID> seatIds = reservation.getItems().stream()
                .map(item -> item.getSeat().getId())
                .collect(Collectors.toList());

        seatRepository.updateSeatStatus(seatIds, SeatStatus.AVAILABLE);

        // Restore tier and event availability
        Map<UUID, Long> tierCounts = reservation.getItems().stream()
                .collect(Collectors.groupingBy(item -> item.getTier().getId(), Collectors.counting()));

        tierCounts.forEach((tierId, count) ->
                ticketTierRepository.incrementAvailableQuantity(tierId, count.intValue()));
        eventRepository.incrementAvailableTickets(eventId, reservation.getTicketCount());

        // Update reservation status
        reservation.setStatus(targetStatus);
        reservation.setCancelledAt(Instant.now());
        reservationRepository.save(reservation);

        // Broadcast availability restored
        seatAvailabilityService.onSeatStatusChanged(eventId, seatIds, SeatStatus.AVAILABLE);

        // Kafka event
        kafkaTemplate.send(KafkaConfig.TOPIC_RESERVATION, eventId.toString(), Map.of(
                "reservationId", reservation.getId().toString(),
                "action", "RELEASED"
        ));

        log.info("Released reservation {}: {} seats back to event {}", 
                reservation.getId(), seatIds.size(), eventId);
    }

    // ── Confirm Reservation (after payment) ─────────────────────────────

    @Transactional
    public void confirmReservation(UUID reservationId) {
        Reservation reservation = reservationRepository.findByIdWithDetails(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", "id", reservationId));

        // Idempotency: skip if already confirmed
        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            log.info("Reservation {} already confirmed, skipping", reservationId);
            return;
        }

        // Only PENDING reservations can be confirmed
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            log.warn("Cannot confirm reservation {} in status {}", reservationId, reservation.getStatus());
            throw new BookingException("Reservation is not in PENDING state", HttpStatus.BAD_REQUEST);
        }

        // Check reservation hasn't expired
        if (reservation.getExpiresAt() != null && reservation.getExpiresAt().isBefore(Instant.now())) {
            log.warn("Attempted to confirm expired reservation {}", reservationId);
            throw new BookingException("Reservation has expired", HttpStatus.GONE, "RESERVATION_EXPIRED");
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setConfirmedAt(Instant.now());
        reservationRepository.save(reservation);

        // Update seats to SOLD
        List<UUID> seatIds = reservation.getItems().stream()
                .map(item -> item.getSeat().getId())
                .collect(Collectors.toList());
        seatRepository.updateSeatStatus(seatIds, SeatStatus.SOLD);

        seatAvailabilityService.onSeatStatusChanged(
                reservation.getEvent().getId(), seatIds, SeatStatus.SOLD);

        // Check if event is sold out
        Event event = reservation.getEvent();
        if (event.getAvailableTickets() <= 0) {
            eventRepository.updateStatus(event.getId(), EventStatus.SOLD_OUT);
        }

        kafkaTemplate.send(KafkaConfig.TOPIC_NOTIFICATION, reservationId.toString(), Map.of(
                "reservationId", reservationId.toString(),
                "userId", reservation.getUser().getId().toString(),
                "eventName", event.getName(),
                "ticketCount", reservation.getTicketCount(),
                "action", "CONFIRMED"
        ));

        log.info("Confirmed reservation {}", reservationId);
    }

    // ── Mappers ─────────────────────────────────────────────────────────

    private ReservationResponse mapToResponse(Reservation r) {
        long remainingSeconds = 0;
        if (r.getStatus() == ReservationStatus.PENDING && r.getExpiresAt() != null) {
            remainingSeconds = Math.max(0,
                    r.getExpiresAt().getEpochSecond() - Instant.now().getEpochSecond());
        }

        List<ReservationResponse.ItemInfo> items = Collections.emptyList();
        if (r.getItems() != null) {
            items = r.getItems().stream()
                    .map(item -> ReservationResponse.ItemInfo.builder()
                            .id(item.getId())
                            .tierName(item.getTier() != null ? item.getTier().getName() : null)
                            .price(item.getPriceAtBooking())
                            .seatLabel(item.getSeat() != null ? item.getSeat().getDisplayLabel() : null)
                            .status(item.getStatus())
                            .build())
                    .collect(Collectors.toList());
        }

        return ReservationResponse.builder()
                .id(r.getId())
                .eventId(r.getEvent().getId())
                .eventName(r.getEvent().getName())
                .venueName(r.getEvent().getVenue() != null ? r.getEvent().getVenue().getName() : null)
                .eventDate(r.getEvent().getEventDate())
                .status(r.getStatus())
                .totalAmount(r.getTotalAmount())
                .currency(r.getCurrency())
                .ticketCount(r.getTicketCount())
                .expiresAt(r.getExpiresAt())
                .confirmedAt(r.getConfirmedAt())
                .items(items)
                .remainingSeconds(remainingSeconds)
                .createdAt(r.getCreatedAt())
                .build();
    }

    private void auditLog(User user, Event event, String action, String resourceType,
                          UUID resourceId, String details, String ipAddress, boolean success) {
        try {
            BookingAuditLog log = BookingAuditLog.builder()
                    .user(user)
                    .event(event)
                    .action(action)
                    .resourceType(resourceType)
                    .resourceId(resourceId.toString())
                    .detailsJson(Map.of("info", details))
                    .ipAddress(ipAddress)
                    .success(success)
                    .build();
            auditLogRepository.save(log);
        } catch (Exception e) {
            ReservationService.log.warn("Failed to write audit log: {}", e.getMessage());
        }
    }
}
