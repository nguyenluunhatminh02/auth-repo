package com.enterprise.auth.service;

import com.enterprise.auth.dto.response.SeatMapResponse;
import com.enterprise.auth.entity.Seat;
import com.enterprise.auth.entity.enums.SeatStatus;
import com.enterprise.auth.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for real-time seat availability using Redis cache + WebSocket broadcasts.
 * Database is the source of truth; Redis is the fast read layer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeatAvailabilityService {

    private static final String SEAT_MAP_KEY = "seat:map:";
    private static final String SEAT_AVAIL_KEY = "seat:avail:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    private final SeatRepository seatRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Get the full seat map for an event, with Redis caching.
     */
    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(UUID eventId) {
        // Try cache first
        String cacheKey = SEAT_MAP_KEY + eventId;
        @SuppressWarnings("unchecked")
        SeatMapResponse cached = (SeatMapResponse) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        // Build from database
        List<Seat> allSeats = seatRepository.findByEventId(eventId);
        SeatMapResponse response = buildSeatMapResponse(eventId, allSeats);

        // Cache
        redisTemplate.opsForValue().set(cacheKey, response, CACHE_TTL);

        return response;
    }

    /**
     * Get available seat count for quick display (cached).
     */
    @Transactional(readOnly = true)
    public long getAvailableCount(UUID eventId) {
        String cacheKey = SEAT_AVAIL_KEY + eventId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return Long.parseLong(cached.toString());
        }

        long count = seatRepository.countByEventIdAndStatus(eventId, SeatStatus.AVAILABLE);
        redisTemplate.opsForValue().set(cacheKey, count, CACHE_TTL);
        return count;
    }

    /**
     * After a seat status change, invalidate cache and broadcast availability update via WebSocket.
     */
    public void onSeatStatusChanged(UUID eventId, List<UUID> seatIds, SeatStatus newStatus) {
        // Invalidate cache
        redisTemplate.delete(SEAT_MAP_KEY + eventId);
        redisTemplate.delete(SEAT_AVAIL_KEY + eventId);

        // Broadcast to all WebSocket subscribers for this event
        Map<String, Object> update = new HashMap<>();
        update.put("eventId", eventId.toString());
        update.put("seatIds", seatIds.stream().map(UUID::toString).collect(Collectors.toList()));
        update.put("status", newStatus.name());
        update.put("availableCount", seatRepository.countByEventIdAndStatus(eventId, SeatStatus.AVAILABLE));

        messagingTemplate.convertAndSend("/topic/events/" + eventId + "/seats", update);
        log.debug("Broadcast seat update for event {}: {} seats -> {}", eventId, seatIds.size(), newStatus);
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private SeatMapResponse buildSeatMapResponse(UUID eventId, List<Seat> allSeats) {
        Map<String, List<Seat>> bySection = allSeats.stream()
                .collect(Collectors.groupingBy(Seat::getSection, LinkedHashMap::new, Collectors.toList()));

        List<SeatMapResponse.SectionInfo> sections = bySection.entrySet().stream()
                .map(entry -> SeatMapResponse.SectionInfo.builder()
                        .section(entry.getKey())
                        .availableCount(entry.getValue().stream()
                                .filter(s -> s.getStatus() == SeatStatus.AVAILABLE).count())
                        .seats(entry.getValue().stream()
                                .map(seat -> SeatMapResponse.SeatInfo.builder()
                                        .id(seat.getId())
                                        .section(seat.getSection())
                                        .rowName(seat.getRowName())
                                        .seatNumber(seat.getSeatNumber())
                                        .status(seat.getStatus())
                                        .price(seat.getEffectivePrice())
                                        .tierName(seat.getTier() != null ? seat.getTier().getName() : null)
                                        .tierId(seat.getTier() != null ? seat.getTier().getId() : null)
                                        .build())
                                .collect(Collectors.toList()))
                        .build())
                .collect(Collectors.toList());

        long totalAvailable = allSeats.stream().filter(s -> s.getStatus() == SeatStatus.AVAILABLE).count();

        return SeatMapResponse.builder()
                .eventId(eventId)
                .sections(sections)
                .totalAvailable(totalAvailable)
                .totalSeats((long) allSeats.size())
                .build();
    }
}
