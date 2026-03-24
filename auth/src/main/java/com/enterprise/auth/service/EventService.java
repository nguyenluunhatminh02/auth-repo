package com.enterprise.auth.service;

import com.enterprise.auth.config.TicketProperties;
import com.enterprise.auth.dto.request.CreateEventRequest;
import com.enterprise.auth.dto.request.CreateTicketTierRequest;
import com.enterprise.auth.dto.response.EventResponse;
import com.enterprise.auth.dto.response.TicketTierResponse;
import com.enterprise.auth.entity.*;
import com.enterprise.auth.entity.enums.EventStatus;
import com.enterprise.auth.exception.BookingException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.EventRepository;
import com.enterprise.auth.repository.TicketTierRepository;
import com.enterprise.auth.repository.VenueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service for managing events, venues, and ticket tiers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final VenueRepository venueRepository;
    private final TicketTierRepository ticketTierRepository;
    private final TicketProperties ticketProperties;

    // ── Read Operations ─────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public EventResponse getEvent(UUID eventId) {
        Event event = eventRepository.findByIdWithDetails(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));
        return mapToEventResponse(event);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> listEvents(Pageable pageable) {
        return eventRepository.findByStatusIn(
                List.of(EventStatus.PUBLISHED, EventStatus.ON_SALE, EventStatus.SOLD_OUT),
                pageable
        ).map(this::mapToEventResponse);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> searchEvents(String query, Pageable pageable) {
        return eventRepository.searchEvents(query,
                List.of(EventStatus.PUBLISHED, EventStatus.ON_SALE, EventStatus.SOLD_OUT), pageable)
                .map(this::mapToEventResponse);
    }

    @Transactional(readOnly = true)
    public List<TicketTierResponse> getTicketTiers(UUID eventId) {
        return ticketTierRepository.findByEventIdOrderBySortOrderAsc(eventId).stream()
                .map(this::mapToTierResponse)
                .collect(Collectors.toList());
    }

    // ── Write Operations (Admin) ────────────────────────────────────────

    @Transactional
    public EventResponse createEvent(CreateEventRequest request, User creator) {
        Venue venue = venueRepository.findById(request.getVenueId())
                .orElseThrow(() -> new ResourceNotFoundException("Venue", "id", request.getVenueId()));

        Event event = Event.builder()
                .name(request.getName())
                .description(request.getDescription())
                .venue(venue)
                .artistName(request.getArtistName())
                .category(request.getCategory())
                .eventDate(request.getEventDate())
                .doorsOpenAt(request.getDoorsOpenAt())
                .status(EventStatus.DRAFT)
                .coverImageUrl(request.getCoverImageUrl())
                .totalTickets(0)
                .availableTickets(0)
                .onSaleAt(request.getOnSaleAt())
                .presaleAt(request.getPresaleAt())
                .maxTicketsPerUser(request.getMaxTicketsPerUser() != null
                        ? request.getMaxTicketsPerUser()
                        : ticketProperties.getReservation().getMaxSeatsPerReservation())
                .queueEnabled(request.getQueueEnabled() != null ? request.getQueueEnabled() : true)
                .createdBy(creator)
                .build();

        event = eventRepository.save(event);
        log.info("Created event: {} ({})", event.getName(), event.getId());
        return mapToEventResponse(event);
    }

    @Transactional
    public TicketTierResponse addTicketTier(UUID eventId, CreateTicketTierRequest request) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BookingException("Cannot add tiers to a non-draft event", HttpStatus.BAD_REQUEST);
        }

        TicketTier tier = TicketTier.builder()
                .event(event)
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .totalQuantity(request.getTotalQuantity())
                .availableQuantity(request.getTotalQuantity())
                .maxPerUser(request.getMaxPerUser())
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .build();

        tier = ticketTierRepository.save(tier);

        // Update event totals
        event.setTotalTickets(event.getTotalTickets() + request.getTotalQuantity());
        event.setAvailableTickets(event.getAvailableTickets() + request.getTotalQuantity());
        eventRepository.save(event);

        log.info("Added tier '{}' ({} tickets) to event {}", tier.getName(), tier.getTotalQuantity(), eventId);
        return mapToTierResponse(tier);
    }

    @Transactional
    public EventResponse publishEvent(UUID eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BookingException("Only DRAFT events can be published", HttpStatus.BAD_REQUEST);
        }
        if (event.getTotalTickets() == 0) {
            throw new BookingException("Cannot publish event with no ticket tiers", HttpStatus.BAD_REQUEST);
        }

        event.setStatus(EventStatus.PUBLISHED);
        event = eventRepository.save(event);
        log.info("Published event: {} ({})", event.getName(), event.getId());
        return mapToEventResponse(event);
    }

    @Transactional
    public EventResponse openSales(UUID eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BookingException("Only PUBLISHED events can be opened for sale", HttpStatus.BAD_REQUEST);
        }

        event.setStatus(EventStatus.ON_SALE);
        event = eventRepository.save(event);
        log.info("Opened sales for event: {} ({})", event.getName(), event.getId());
        return mapToEventResponse(event);
    }

    // ── Mappers ─────────────────────────────────────────────────────────

    public EventResponse mapToEventResponse(Event event) {
        EventResponse.EventResponseBuilder builder = EventResponse.builder()
                .id(event.getId())
                .name(event.getName())
                .description(event.getDescription())
                .artistName(event.getArtistName())
                .category(event.getCategory())
                .eventDate(event.getEventDate())
                .doorsOpenAt(event.getDoorsOpenAt())
                .status(event.getStatus())
                .coverImageUrl(event.getCoverImageUrl())
                .totalTickets(event.getTotalTickets())
                .availableTickets(event.getAvailableTickets())
                .onSaleAt(event.getOnSaleAt())
                .presaleAt(event.getPresaleAt())
                .maxTicketsPerUser(event.getMaxTicketsPerUser())
                .queueEnabled(event.getQueueEnabled())
                .createdAt(event.getCreatedAt());

        if (event.getVenue() != null) {
            builder.venue(EventResponse.VenueInfo.builder()
                    .id(event.getVenue().getId())
                    .name(event.getVenue().getName())
                    .city(event.getVenue().getCity())
                    .state(event.getVenue().getState())
                    .country(event.getVenue().getCountry())
                    .capacity(event.getVenue().getCapacity())
                    .imageUrl(event.getVenue().getImageUrl())
                    .build());
        }

        if (event.getTicketTiers() != null) {
            builder.ticketTiers(event.getTicketTiers().stream()
                    .map(this::mapToTierResponse)
                    .collect(Collectors.toList()));
        }

        return builder.build();
    }

    private TicketTierResponse mapToTierResponse(TicketTier tier) {
        return TicketTierResponse.builder()
                .id(tier.getId())
                .name(tier.getName())
                .description(tier.getDescription())
                .price(tier.getPrice())
                .currency(tier.getCurrency())
                .totalQuantity(tier.getTotalQuantity())
                .availableQuantity(tier.getAvailableQuantity())
                .maxPerUser(tier.getMaxPerUser())
                .sortOrder(tier.getSortOrder())
                .build();
    }
}
