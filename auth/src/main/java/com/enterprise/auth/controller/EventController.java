package com.enterprise.auth.controller;

import com.enterprise.auth.dto.request.CreateEventRequest;
import com.enterprise.auth.dto.request.CreateTicketTierRequest;
import com.enterprise.auth.dto.response.*;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.EventService;
import com.enterprise.auth.service.SeatAvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for event discovery, details, and admin management.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
@Tag(name = "Events", description = "Event discovery, details, and admin management")
public class EventController {

    private final EventService eventService;
    private final SeatAvailabilityService seatAvailabilityService;
    private final UserRepository userRepository;

    // ── Public Endpoints ────────────────────────────────────────────────

    @GetMapping
    @Operation(summary = "List events", description = "Browse published/on-sale events")
    public ResponseEntity<Page<EventResponse>> listEvents(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(eventService.listEvents(pageable));
    }

    @GetMapping("/search")
    @Operation(summary = "Search events", description = "Search events by name or artist")
    public ResponseEntity<Page<EventResponse>> searchEvents(
            @RequestParam String q,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(eventService.searchEvents(q, pageable));
    }

    @GetMapping("/{eventId}")
    @Operation(summary = "Get event details", description = "Full event details with venue and ticket tiers")
    public ResponseEntity<EventResponse> getEvent(@PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.getEvent(eventId));
    }

    @GetMapping("/{eventId}/tiers")
    @Operation(summary = "Get ticket tiers", description = "List ticket tiers for an event")
    public ResponseEntity<List<TicketTierResponse>> getTicketTiers(@PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.getTicketTiers(eventId));
    }

    @GetMapping("/{eventId}/seats")
    @Operation(summary = "Get seat map", description = "Real-time seat availability map")
    public ResponseEntity<SeatMapResponse> getSeatMap(@PathVariable UUID eventId) {
        return ResponseEntity.ok(seatAvailabilityService.getSeatMap(eventId));
    }

    // ── Admin Endpoints ─────────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Create event (Admin)", description = "Create a new event")
    public ResponseEntity<EventResponse> createEvent(
            @Valid @RequestBody CreateEventRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User creator = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventService.createEvent(request, creator));
    }

    @PostMapping("/{eventId}/tiers")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Add ticket tier (Admin)", description = "Add a ticket tier to a draft event")
    public ResponseEntity<TicketTierResponse> addTicketTier(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreateTicketTierRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventService.addTicketTier(eventId, request));
    }

    @PostMapping("/{eventId}/publish")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Publish event (Admin)", description = "Move event from DRAFT to PUBLISHED")
    public ResponseEntity<EventResponse> publishEvent(@PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.publishEvent(eventId));
    }

    @PostMapping("/{eventId}/open-sales")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Open sales (Admin)", description = "Move event from PUBLISHED to ON_SALE")
    public ResponseEntity<EventResponse> openSales(@PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.openSales(eventId));
    }
}
