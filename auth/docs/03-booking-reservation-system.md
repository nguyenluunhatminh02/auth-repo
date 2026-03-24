# 03 - Booking & Reservation System

## Tổng quan

Booking system là core critical path, thiết kế để chống oversell dưới high concurrency (hàng ngàn user đặt cùng lúc). Sử dụng **3 lớp bảo vệ**: Distributed Lock (Redisson) → Pessimistic DB Lock → Optimistic Version Check.

## 1. Anti-Oversell Strategy (3-Layer Protection)

### Layer 1: Distributed Lock (Redisson)

```
Lock key: "lock:reservation:{eventId}:{tierId}"
Timeout: 15 seconds (configurable)
```

- Serialize tất cả booking requests cho cùng event+tier
- Chỉ 1 thread xử lý seat selection tại 1 thời điểm
- Các thread khác wait tối đa 15s → `LOCK_TIMEOUT` (429)

### Layer 2: Pessimistic Database Lock

```sql
-- SeatRepository.findAvailableSeatsForUpdate()
SELECT s FROM Seat s 
WHERE s.event.id = :eventId AND s.id IN :seatIds AND s.status = 'AVAILABLE'
FOR UPDATE  -- @Lock(LockModeType.PESSIMISTIC_WRITE)
```

- `SELECT ... FOR UPDATE` lock rows tại DB level
- Ngăn 2 transactions đọc cùng seat đồng thời
- Row-level lock → chỉ lock seats cần thiết, không lock toàn bộ table

### Layer 3: Optimistic Version Check

```sql
-- TicketTierRepository.decrementAvailableQuantity()
UPDATE ticket_tiers SET 
  available_quantity = available_quantity - :count,
  version = version + 1
WHERE id = :tierId 
  AND available_quantity >= :count  -- prevent negative
  AND version = :version            -- optimistic lock
```

- `@Version` field trên `TicketTier` entity
- Nếu version mismatch (concurrent update) → return 0 rows updated
- Service detect và rollback: `OPTIMISTIC_LOCK_FAILURE`

### Layer 3b: Event-Level Safeguard

```sql
-- EventRepository.decrementAvailableTickets()
UPDATE events SET available_tickets = available_tickets - :count
WHERE id = :eventId AND available_tickets >= :count
```

- `WHERE available_tickets >= :count` ngăn available đi xuống âm
- Nếu không đủ vé → rollback tier + seats → `INSUFFICIENT_TICKETS`

## 2. Reservation Flow (Step-by-Step)

**Endpoint**: `POST /api/v1/bookings/reserve`

**Request:**
```json
{
  "eventId": "event-uuid",
  "tierId": "tier-uuid",
  "seatIds": ["seat-1", "seat-2"],  // assigned seating
  "quantity": 2                      // general admission (nếu không có seatIds)
}
```

### Step 1: Validate Event Status
```java
Event event = eventRepository.findByIdWithDetails(eventId);
if (event.getStatus() != EventStatus.ON_SALE) → 400 BAD_REQUEST
```

### Step 2: Check Per-User Ticket Limit
```java
long existingCount = reservationRepository.sumTicketCountByUserAndEvent(
    userId, eventId, List.of(PENDING, CONFIRMED));
// Counts cả PENDING (đang chờ pay) và CONFIRMED
// Default max per user = event.maxTicketsPerUser (default 4)
if (existingCount + requestedCount > maxPerUser) → 409 TICKET_LIMIT_EXCEEDED
```

### Step 3: Acquire Distributed Lock
```java
RLock lock = redissonClient.getLock("lock:reservation:" + eventId + ":" + tierId);
boolean acquired = lock.tryLock(15, TimeUnit.SECONDS);
if (!acquired) → 429 LOCK_TIMEOUT
```

### Step 4: Select & Lock Seats

**Assigned Seating** (user chọn ghế cụ thể):
```java
seats = seatRepository.findAvailableSeatsForUpdate(eventId, seatIds);
// PESSIMISTIC_WRITE lock
if (seats.size() != seatIds.size()) → 409 SEATS_UNAVAILABLE
```

**General Admission** (hệ thống chọn tự động):
```java
seats = seatRepository.findAvailableSeatsForUpdate(eventId, tierId, PageRequest.of(0, count));
// Lấy N seats available đầu tiên (theo section, row, number order)
if (seats.size() < count) → 409 INSUFFICIENT_SEATS
```

### Step 5: Update Seat Status
```java
seatRepository.updateSeatStatus(seatIds, SeatStatus.RESERVED);
// Batch update: AVAILABLE → RESERVED
```

### Step 6: Decrement Availability (Atomic)
```java
// Tier level (with optimistic lock)
int tierUpdated = ticketTierRepository.decrementAvailableQuantity(tierId, count, version);
if (tierUpdated == 0) {
    seatRepository.updateSeatStatus(seatIds, SeatStatus.AVAILABLE); // Rollback
    throw OPTIMISTIC_LOCK_FAILURE;
}

// Event level (with guard clause)
int eventUpdated = eventRepository.decrementAvailableTickets(eventId, count);
if (eventUpdated == 0) {
    ticketTierRepository.incrementAvailableQuantity(tierId, count);  // Rollback
    seatRepository.updateSeatStatus(seatIds, SeatStatus.AVAILABLE); // Rollback
    throw INSUFFICIENT_TICKETS;
}
```

### Step 7: Create Reservation
```java
Reservation reservation = Reservation.builder()
    .user(user).event(event)
    .status(ReservationStatus.PENDING)
    .totalAmount(calculateTotal(seats))
    .ticketCount(count)
    .expiresAt(Instant.now().plusSeconds(600))  // 10 min expiry
    .build();
```

### Step 8: Create Reservation Items
```java
for (Seat seat : seats) {
    ReservationItem item = ReservationItem.builder()
        .reservation(reservation)
        .seat(seat)
        .tier(seat.getTier())
        .priceAtBooking(seat.getEffectivePrice())  // Lock price at booking time
        .status("PENDING")
        .build();
    reservation.addItem(item);
}
```

### Step 9: Broadcast + Notify
```java
// WebSocket: real-time seat map update
seatAvailabilityService.onSeatStatusChanged(eventId, seatIds, RESERVED);

// Kafka: async notification
kafkaTemplate.send(KafkaConfig.TOPIC_RESERVATION, eventId, {
    reservationId, userId, eventId, ticketCount, totalAmount, expiresAt, action: "CREATED"
});
```

### Step 10: Release Lock
```java
finally {
    if (lock.isHeldByCurrentThread()) {
        lock.unlock();
    }
}
```

## 3. Reservation Status Lifecycle

```
┌─────────┐    create     ┌─────────┐
│         │──────────────→│ PENDING │
│  (new)  │               └────┬────┘
└─────────┘                    │
                    ┌──────────┼──────────┐
                    │          │          │
              payment ok    expired    user cancel
                    │          │          │
               ┌────▼────┐ ┌──▼──────┐ ┌─▼────────┐
               │CONFIRMED│ │ EXPIRED │ │CANCELLED │
               └─────────┘ └─────────┘ └──────────┘
```

### Seat Status Lifecycle

```
AVAILABLE → RESERVED (booking) → SOLD (payment confirmed)
    ↑                                      
    └──────── (cancellation/expiry) ───────┘
```

## 4. Cancel Reservation

**Endpoint**: `POST /api/v1/bookings/{reservationId}/cancel`

```java
1. Validate ownership (user.id == reservation.user.id)
2. Validate status == PENDING (chỉ cancel khi chưa pay)
3. releaseReservation():
   a. Update seats → AVAILABLE
   b. Increment tier.availableQuantity
   c. Increment event.availableTickets
   d. Set status → CANCELLED, cancelledAt = now()
4. WebSocket broadcast: seats available again
5. Kafka publish: RELEASED event
6. Audit log: RESERVATION_CANCELLED
```

## 5. Reservation Expiry (Scheduled)

**File**: `ReservationExpiryService.java`

```java
@Scheduled(fixedDelay = "30000")  // Every 30 seconds
public void expireReservations() {
    List<Reservation> expired = reservationRepository.findExpiredReservations(
        ReservationStatus.PENDING, Instant.now());
    
    for (Reservation r : expired) {
        reservationService.releaseReservation(r, ReservationStatus.EXPIRED);
    }
}
```

- Chạy mỗi 30s (configurable: `ticket.reservation.cleanup-interval-ms`)
- Tìm tất cả reservations: status=PENDING AND expiresAt < now
- Release seats và restore availability
- Mỗi reservation xử lý independent (1 lỗi không ảnh hưởng các cái khác)

## 6. Seat Entity & Pricing

### Seat Model
```java
@Entity
public class Seat {
    UUID id;
    Venue venue;
    Event event;
    TicketTier tier;
    String section;      // "VIP", "Floor", "Balcony"
    String rowName;      // "A", "B", "C"
    Integer seatNumber;  // 1, 2, 3
    SeatStatus status;   // AVAILABLE, RESERVED, SOLD
    BigDecimal priceOverride;  // Optional per-seat pricing
    Long version;        // @Version for optimistic locking
    
    // Effective price: priceOverride > tier.price > 0
    public BigDecimal getEffectivePrice() {
        return priceOverride != null ? priceOverride : tier.getPrice();
    }
}
```

### Unique Constraint
```sql
UNIQUE(event_id, section, row_name, seat_number)
```

## 7. TicketTier & Optimistic Locking

```java
@Entity
public class TicketTier {
    UUID id;
    Event event;
    String name;           // "VIP", "General", "Early Bird"
    BigDecimal price;      // Base price
    String currency;       // "USD"
    Integer totalQuantity;
    Integer availableQuantity;
    Integer maxPerUser;    // Optional per-tier limit
    Integer sortOrder;
    Long version;          // @Version - critical for anti-oversell
}
```

### Decrement Query (Anti-Oversell)
```sql
UPDATE ticket_tiers 
SET available_quantity = available_quantity - :count,
    version = version + 1
WHERE id = :tierId 
  AND available_quantity >= :count 
  AND version = :version
```

- `available_quantity >= :count`: ngăn negative inventory
- `version = :version`: detect concurrent updates
- Return 0 nếu concurrent conflict → service rollback

## 8. Seat Availability (Real-Time)

**File**: `SeatAvailabilityService.java`

### Caching Strategy
- **Redis cache**: `seat:map:{eventId}` và `seat:avail:{eventId}`
- **TTL**: 5 minutes
- **Invalidation**: on any seat status change

### WebSocket Broadcast
Khi seat status thay đổi:
```java
messagingTemplate.convertAndSend("/topic/events/{eventId}/seats", {
    "eventId": "uuid",
    "seatIds": ["seat-1", "seat-2"],
    "status": "RESERVED",
    "availableCount": 498
});
```

Frontend subscribe `/topic/events/{eventId}/seats` để cập nhật seat map real-time.

## 9. Configuration

```yaml
ticket:
  reservation:
    expiration-seconds: 600       # 10 min to complete payment
    cleanup-interval-ms: 30000    # Check expired every 30s
    max-seats-per-reservation: 6  # Max seats per booking
    lock-timeout-seconds: 15      # Distributed lock wait time
```

## 10. Database Indexes

```sql
-- Reservation indexes
idx_reservations_user (user_id)
idx_reservations_event (event_id)
idx_reservations_status (status)

-- Seat indexes
idx_seats_venue (venue_id)
idx_seats_event (event_id)
idx_seats_tier (tier_id)
idx_seats_section (event_id, section)
uk_seats_event_section_row_number (event_id, section, row_name, seat_number)

-- TicketTier indexes
idx_ticket_tiers_event (event_id)
```

## 11. Error Codes

| Code | HTTP | Meaning |
|------|------|---------|
| `TICKET_LIMIT_EXCEEDED` | 409 | User đã đạt giới hạn vé cho event này |
| `SEATS_UNAVAILABLE` | 409 | Ghế đã được đặt bởi người khác |
| `INSUFFICIENT_SEATS` | 409 | Không đủ ghế available trong tier |
| `OPTIMISTIC_LOCK_FAILURE` | 409 | Concurrent booking conflict |
| `INSUFFICIENT_TICKETS` | 409 | Event không còn đủ vé |
| `LOCK_TIMEOUT` | 429 | High demand, thử lại sau |
| `BOOKING_ERROR` | varies | General booking error |

## 12. Concurrency Testing Scenarios

Để test oversell protection:

```
Scenario 1: 100 users book cùng 1 ghế
→ Chỉ 1 user thành công, 99 nhận SEATS_UNAVAILABLE

Scenario 2: 50 users book 2 ghế mỗi người, chỉ có 10 ghế
→ 5 users thành công, 45 nhận INSUFFICIENT_SEATS

Scenario 3: Network partition (Redis down)
→ Redisson lock fails → LOCK_TIMEOUT
→ DB pessimistic lock vẫn protect (second layer)

Scenario 4: Reservation expires during payment
→ ReservationExpiryService releases seats
→ Payment initiation fails: RESERVATION_EXPIRED
→ Seats available cho người khác
```
