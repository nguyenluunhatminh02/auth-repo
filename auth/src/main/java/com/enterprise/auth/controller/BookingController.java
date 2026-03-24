package com.enterprise.auth.controller;

import com.enterprise.auth.dto.request.ReserveTicketsRequest;
import com.enterprise.auth.dto.response.ReservationResponse;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for ticket booking operations.
 * Handles the critical reservation flow with high-concurrency support.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
@SecurityRequirement(name = "Bearer Authentication")
@Tag(name = "Bookings", description = "Ticket reservation and booking management")
public class BookingController {

    private final ReservationService reservationService;
    private final UserRepository userRepository;

    @PostMapping("/reserve")
    @Operation(summary = "Reserve tickets",
            description = "Reserve seats with distributed locking. Returns reservation with expiration timer.")
    public ResponseEntity<ReservationResponse> reserveTickets(
            @Valid @RequestBody ReserveTicketsRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest) {
        User user = getUser(principal);
        String ipAddress = httpRequest.getRemoteAddr();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.reserveTickets(request, user, ipAddress));
    }

    @GetMapping
    @Operation(summary = "Get my reservations", description = "List all reservations for the authenticated user")
    public ResponseEntity<List<ReservationResponse>> getMyReservations(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reservationService.getUserReservations(principal.getId()));
    }

    @GetMapping("/{reservationId}")
    @Operation(summary = "Get reservation details", description = "Get a specific reservation with items")
    public ResponseEntity<ReservationResponse> getReservation(
            @PathVariable UUID reservationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                reservationService.getReservation(reservationId, principal.getId()));
    }

    @PostMapping("/{reservationId}/cancel")
    @Operation(summary = "Cancel reservation", description = "Cancel a pending reservation and release seats")
    public ResponseEntity<ReservationResponse> cancelReservation(
            @PathVariable UUID reservationId,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest) {
        User user = getUser(principal);
        return ResponseEntity.ok(
                reservationService.cancelReservation(reservationId, user, httpRequest.getRemoteAddr()));
    }

    private User getUser(UserPrincipal principal) {
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
    }
}
