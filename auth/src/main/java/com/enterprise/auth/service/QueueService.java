package com.enterprise.auth.service;

import com.enterprise.auth.config.KafkaConfig;
import com.enterprise.auth.config.TicketProperties;
import com.enterprise.auth.dto.response.QueuePositionResponse;
import com.enterprise.auth.entity.Event;
import com.enterprise.auth.entity.QueueEntry;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.entity.enums.EventStatus;
import com.enterprise.auth.entity.enums.QueueStatus;
import com.enterprise.auth.exception.BookingException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.EventRepository;
import com.enterprise.auth.repository.QueueEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.data.domain.Pageable;

/**
 * Virtual queue service for high-demand events (Taylor Swift-scale).
 * Uses Redis Sorted Set for O(1) position lookups and fair ordering.
 *
 * Flow:
 * 1. User joins queue → gets position number + queue token
 * 2. Scheduler processes batches: moves WAITING → ACTIVE
 * 3. ACTIVE users get a time window to complete their booking
 * 4. Expired ACTIVE slots are recycled
 *
 * WebSocket pushes real-time position updates to queued users.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueueService {

    private static final String QUEUE_ZSET_KEY = "queue:event:";
    private static final String QUEUE_COUNTER_KEY = "queue:counter:";

    private final QueueEntryRepository queueEntryRepository;
    private final EventRepository eventRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final TicketProperties ticketProperties;

    // ── Join Queue ──────────────────────────────────────────────────────

    @Transactional
    public QueuePositionResponse joinQueue(UUID eventId, User user) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        if (event.getStatus() != EventStatus.ON_SALE && event.getStatus() != EventStatus.PUBLISHED) {
            throw new BookingException("Event is not accepting queue entries", HttpStatus.BAD_REQUEST);
        }

        // Check if already in queue
        Optional<QueueEntry> existing = queueEntryRepository.findByUserIdAndEventId(user.getId(), eventId);
        if (existing.isPresent() && existing.get().getStatus() != QueueStatus.EXPIRED
                && existing.get().getStatus() != QueueStatus.COMPLETED) {
            return mapToResponse(existing.get(), event);
        }

        // Assign position (atomic counter in Redis)
        String counterKey = QUEUE_COUNTER_KEY + eventId;
        Long position = stringRedisTemplate.opsForValue().increment(counterKey);
        if (position != null && position == 1) {
            stringRedisTemplate.expire(counterKey, Duration.ofHours(24));
        }

        String queueToken = UUID.randomUUID().toString();

        QueueEntry entry = QueueEntry.builder()
                .user(user)
                .event(event)
                .queueToken(queueToken)
                .position(position != null ? position.intValue() : 1)
                .status(QueueStatus.WAITING)
                .joinedAt(Instant.now())
                .build();
        entry = queueEntryRepository.save(entry);

        // Add to Redis Sorted Set (score = position for ordering)
        String zsetKey = QUEUE_ZSET_KEY + eventId;
        stringRedisTemplate.opsForZSet().add(zsetKey, user.getId().toString(), position != null ? position : 1);

        log.info("User {} joined queue for event {} at position {}", user.getId(), eventId, position);

        return mapToResponse(entry, event);
    }

    // ── Get Queue Position ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public QueuePositionResponse getQueuePosition(UUID eventId, User user) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        QueueEntry entry = queueEntryRepository.findByUserIdAndEventId(user.getId(), eventId)
                .orElseThrow(() -> new BookingException("Not in queue for this event", HttpStatus.NOT_FOUND));

        return mapToResponse(entry, event);
    }

    @Transactional(readOnly = true)
    public QueuePositionResponse getPositionByToken(String queueToken) {
        QueueEntry entry = queueEntryRepository.findByQueueToken(queueToken)
                .orElseThrow(() -> new BookingException("Invalid queue token", HttpStatus.NOT_FOUND));

        Event event = entry.getEvent();
        return mapToResponse(entry, event);
    }

    // ── Validate Queue Token ────────────────────────────────────────────

    public boolean isQueueTokenActive(String queueToken) {
        Optional<QueueEntry> entry = queueEntryRepository.findByQueueToken(queueToken);
        return entry.isPresent() && entry.get().getStatus() == QueueStatus.ACTIVE
                && (entry.get().getExpiresAt() == null || entry.get().getExpiresAt().isAfter(Instant.now()));
    }

    // ── Scheduled: Process Queue Batches ────────────────────────────────

    @Scheduled(fixedDelayString = "${ticket.queue.process-interval-ms:5000}")
    @Transactional
    public void processQueueBatches() {
        // Find all ON_SALE events with queue enabled
        List<Event> events = eventRepository.findByStatusIn(
                List.of(EventStatus.ON_SALE), Pageable.unpaged()).getContent();

        for (Event event : events) {
            if (event.getQueueEnabled() == null || !event.getQueueEnabled()) continue;
            if (event.getAvailableTickets() <= 0) continue;

            processEventQueue(event);
        }
    }

    private void processEventQueue(Event event) {
        UUID eventId = event.getId();
        int batchSize = ticketProperties.getQueue().getBatchSize();
        int activeDuration = ticketProperties.getQueue().getActiveSlotDurationSeconds();

        // First expire any timed-out active entries
        queueEntryRepository.expireActiveEntries(Instant.now());

        // Get next batch of WAITING entries
        List<QueueEntry> waiting = queueEntryRepository
                .findByEventIdAndStatusOrderByPosition(eventId, QueueStatus.WAITING);

        int toActivate = Math.min(batchSize, waiting.size());
        AtomicInteger activated = new AtomicInteger(0);

        waiting.stream().limit(toActivate).forEach(entry -> {
            entry.setStatus(QueueStatus.ACTIVE);
            entry.setActivatedAt(Instant.now());
            entry.setExpiresAt(Instant.now().plusSeconds(activeDuration));
            queueEntryRepository.save(entry);

            // Notify user via WebSocket that it's their turn
            messagingTemplate.convertAndSendToUser(
                    entry.getUser().getId().toString(),
                    "/queue/position",
                    mapToResponse(entry, event));

            activated.incrementAndGet();
        });

        if (activated.get() > 0) {
            log.info("Activated {} users from queue for event {}", activated.get(), eventId);

            // Broadcast updated queue stats
            broadcastQueueStats(event);
        }
    }

    private void broadcastQueueStats(Event event) {
        String zsetKey = QUEUE_ZSET_KEY + event.getId();
        Long totalInQueue = stringRedisTemplate.opsForZSet().size(zsetKey);

        Map<String, Object> stats = Map.of(
                "eventId", event.getId().toString(),
                "totalInQueue", totalInQueue != null ? totalInQueue : 0,
                "availableTickets", event.getAvailableTickets()
        );
        messagingTemplate.convertAndSend("/topic/events/" + event.getId() + "/queue", stats);
    }

    // ── Complete Queue Entry (after booking) ────────────────────────────

    @Transactional
    public void completeQueueEntry(UUID userId, UUID eventId) {
        queueEntryRepository.findByUserIdAndEventId(userId, eventId).ifPresent(entry -> {
            entry.setStatus(QueueStatus.COMPLETED);
            entry.setCompletedAt(Instant.now());
            queueEntryRepository.save(entry);

            // Remove from Redis
            stringRedisTemplate.opsForZSet().remove(QUEUE_ZSET_KEY + eventId, userId.toString());
        });
    }

    // ── Mapper ──────────────────────────────────────────────────────────

    private QueuePositionResponse mapToResponse(QueueEntry entry, Event event) {
        Long aheadOfYou = queueEntryRepository.countAheadInQueue(
                event.getId(), QueueStatus.WAITING, entry.getPosition());

        String zsetKey = QUEUE_ZSET_KEY + event.getId();
        Long totalInQueue = stringRedisTemplate.opsForZSet().size(zsetKey);

        // Estimate wait: batch interval * (position / batch size)
        long estimatedWait = 0;
        if (entry.getStatus() == QueueStatus.WAITING) {
            int batchSize = ticketProperties.getQueue().getBatchSize();
            long intervalSec = ticketProperties.getQueue().getProcessIntervalMs() / 1000;
            estimatedWait = (aheadOfYou != null ? aheadOfYou : 0) / Math.max(1, batchSize) * intervalSec;
        }

        return QueuePositionResponse.builder()
                .eventId(event.getId())
                .eventName(event.getName())
                .status(entry.getStatus())
                .position(entry.getPosition())
                .aheadOfYou(aheadOfYou != null ? aheadOfYou : 0)
                .totalInQueue(totalInQueue != null ? totalInQueue : 0)
                .queueToken(entry.getQueueToken())
                .estimatedWaitSeconds(estimatedWait)
                .joinedAt(entry.getJoinedAt())
                .activatedAt(entry.getActivatedAt())
                .expiresAt(entry.getExpiresAt())
                .build();
    }
}
