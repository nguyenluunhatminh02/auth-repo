# 05 - Virtual Queue System

## Tổng quan

Virtual Queue system xử lý high-demand events (Taylor Swift-scale) bằng cách đưa users vào hàng đợi có thứ tự và release theo batch. Sử dụng Redis Sorted Set cho O(1) position lookup và WebSocket cho real-time updates.

## 1. Queue Architecture

```
User joins → Redis Sorted Set (position) → DB (persistent) → WebSocket (notify)

Scheduler (every 5s):
  WAITING users → ACTIVE (batch of 100)
  ACTIVE users → Time window to book (15 min)
  Expired ACTIVE → Recycle slot
```

### Redis Data Structures

```
queue:event:{eventId}     → Sorted Set (member=userId, score=position)
queue:counter:{eventId}   → Atomic Integer (position counter, TTL 24h)
```

## 2. Join Queue

**Endpoint**: `POST /api/v1/queue/join/{eventId}`

### Flow

```java
1. Validate event status: ON_SALE or PUBLISHED
2. Check if user already in queue (not EXPIRED or COMPLETED)
   → If yes, return existing position
3. Get next position: Redis INCR queue:counter:{eventId}
4. Create QueueEntry (DB): WAITING status
5. Add to Redis Sorted Set (score = position)
6. Return queue position response
```

### QueueEntry Entity

```java
@Entity
public class QueueEntry {
    UUID id;
    User user;
    Event event;
    String queueToken;    // Unique token for position lookup
    Integer position;     // Assignment order
    QueueStatus status;   // WAITING, ACTIVE, COMPLETED, EXPIRED
    Instant joinedAt;
    Instant activatedAt;
    Instant expiresAt;    // When ACTIVE slot expires
    Instant completedAt;
}
```

### Response

```json
{
  "eventId": "event-uuid",
  "eventName": "Taylor Swift - Eras Tour",
  "status": "WAITING",
  "position": 1542,
  "aheadOfYou": 1541,
  "totalInQueue": 5000,
  "queueToken": "unique-token-uuid",
  "estimatedWaitSeconds": 450,
  "joinedAt": "2026-02-11T10:00:00Z"
}
```

## 3. Queue Processing (Scheduler)

**File**: `QueueService.processQueueBatches()`

```java
@Scheduled(fixedDelay = "5000")  // Every 5 seconds
@Transactional
public void processQueueBatches() {
    // Find all ON_SALE events with queue enabled
    List<Event> events = eventRepository.findByStatusIn(List.of(ON_SALE));
    
    for (Event event : events) {
        if (!event.getQueueEnabled()) continue;
        if (event.getAvailableTickets() <= 0) continue;
        
        processEventQueue(event);
    }
}
```

### Process Single Event Queue

```java
private void processEventQueue(Event event) {
    // 1. Expire timed-out ACTIVE entries
    queueEntryRepository.expireActiveEntries(Instant.now());
    
    // 2. Get WAITING entries ordered by position
    List<QueueEntry> waiting = queueEntryRepository
        .findByEventIdAndStatusOrderByPosition(eventId, WAITING);
    
    // 3. Activate batch (default 100)
    int toActivate = Math.min(batchSize, waiting.size());
    
    waiting.stream().limit(toActivate).forEach(entry -> {
        entry.setStatus(QueueStatus.ACTIVE);
        entry.setActivatedAt(Instant.now());
        entry.setExpiresAt(Instant.now().plusSeconds(900));  // 15 min window
        queueEntryRepository.save(entry);
        
        // WebSocket: notify user it's their turn!
        messagingTemplate.convertAndSendToUser(
            userId, "/queue/position", queuePositionResponse);
    });
    
    // 4. Broadcast queue stats
    broadcastQueueStats(event);
}
```

## 4. Queue Status Lifecycle

```
┌─────────┐   join    ┌─────────┐
│         │─────────→│ WAITING  │
│  (new)  │          └────┬─────┘
└─────────┘               │
                    scheduler batch
                          │
                     ┌────▼─────┐    booking done
                     │  ACTIVE  │──────────────→ COMPLETED
                     └────┬─────┘
                          │
                     slot timeout
                          │
                     ┌────▼─────┐
                     │ EXPIRED  │
                     └──────────┘
```

### Status Meanings

| Status | Meaning | Action |
|--------|---------|--------|
| `WAITING` | Đang chờ trong hàng đợi | Chờ scheduler activate |
| `ACTIVE` | Đến lượt, có 15 phút để đặt vé | User có thể book |
| `COMPLETED` | Đã đặt vé thành công | Xóa khỏi Redis |
| `EXPIRED` | Hết thời gian active slot | Slot recycled |

## 5. Get Queue Position

**Endpoint**: `GET /api/v1/queue/position/{eventId}`

```json
{
  "eventId": "event-uuid",
  "eventName": "Taylor Swift - Eras Tour",
  "status": "WAITING",
  "position": 1542,
  "aheadOfYou": 342,
  "totalInQueue": 5000,
  "queueToken": "token-uuid",
  "estimatedWaitSeconds": 450
}
```

### Estimated Wait Calculation

```java
estimatedWait = (aheadOfYou / batchSize) * (processIntervalMs / 1000)
// Example: 342 ahead / 100 batch * 5 seconds = 15 seconds
```

## 6. Queue Token Validation

**Endpoint**: `GET /api/v1/queue/token/{queueToken}`

- Validate queue token status
- Returns position info
- Used by frontend để check if user's turn

```java
public boolean isQueueTokenActive(String queueToken) {
    QueueEntry entry = findByQueueToken(queueToken);
    return entry.status == ACTIVE 
        && (entry.expiresAt == null || entry.expiresAt.isAfter(now));
}
```

## 7. Complete Queue Entry

Sau khi user book thành công:

```java
public void completeQueueEntry(UUID userId, UUID eventId) {
    entry.setStatus(QueueStatus.COMPLETED);
    entry.setCompletedAt(Instant.now());
    
    // Remove from Redis Sorted Set
    stringRedisTemplate.opsForZSet().remove(QUEUE_ZSET_KEY + eventId, userId);
}
```

## 8. WebSocket Integration

### Channels

| Destination | Content | Trigger |
|------------|---------|---------|
| `/user/{userId}/queue/position` | Position update | Batch activation |
| `/topic/events/{eventId}/queue` | Queue stats | After each batch |

### Queue Stats Broadcast

```json
{
  "eventId": "event-uuid",
  "totalInQueue": 4900,
  "availableTickets": 500
}
```

## 9. Configuration

```yaml
ticket:
  queue:
    batch-size: 100                     # Users activated per batch
    process-interval-ms: 5000           # Scheduler interval (5s)
    active-slot-duration-seconds: 900   # 15 min to complete booking
    activation-threshold: 50            # Min queue size to enable
```

## 10. Database Queries

### Expire Active Entries (Bulk Update)

```sql
UPDATE queue_entries 
SET status = 'EXPIRED' 
WHERE status = 'ACTIVE' AND expires_at < :now
```

### Count Ahead in Queue

```sql
SELECT COUNT(q) FROM QueueEntry q 
WHERE q.event.id = :eventId 
  AND q.status = :status 
  AND q.position < :position
```

### Unique Constraint

```sql
UNIQUE(user_id, event_id)  -- Each user can only be in queue once per event
```

## 11. Indexes

```sql
idx_queue_entries_event_status (event_id, status)
idx_queue_entries_token (queue_token)
uk_queue_entries_user_event (user_id, event_id) UNIQUE
```

## 12. Scalability Considerations

### Redis Sorted Set Performance
- `ZADD`: O(log N) - add to queue
- `ZRANK`: O(log N) - get position
- `ZCARD`: O(1) - total in queue
- `ZREM`: O(log N) - remove from queue

### Batch Processing
- Default 100 per batch, every 5 seconds
- Throughput: ~1200 users/minute
- Adjustable: increase `batch-size` and decrease `process-interval-ms`

### For >100K concurrent users:
1. Increase Redis memory
2. Increase batch-size to 500-1000
3. Decrease interval to 2-3 seconds
4. Consider sharding queue by event
