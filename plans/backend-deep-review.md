# Backend Deep Review — Logic, Concurrency, Performance, Unit Tests, Swagger

## 1. Critical Bugs & Logic Issues Found

### 🔴 BUG-1: ReservationService — Distributed Lock Outside Transaction Boundary

**File:** `auth/src/main/java/com/enterprise/auth/service/ReservationService.java:62-205`

**Issue:** The `reserveTickets()` method is `@Transactional` AND uses a Redisson distributed lock. The lock is acquired INSIDE the transaction, but the transaction may not be committed when the lock is released. This creates a **race window**:

1. Thread A acquires lock → reserves seats → releases lock → **transaction still committing**
2. Thread B acquires lock → reads stale data (Thread A's transaction not yet committed)
3. Both threads may succeed → **double-booking**

**Fix:** Either:
- Move `@Transactional` to an inner method and acquire the lock outside the transaction, OR
- Use `TransactionTemplate` for programmatic transaction management inside the lock, OR  
- Add `@Transactional(propagation = Propagation.REQUIRES_NEW)` to an inner method that does the DB work

```java
// BEFORE (buggy):
@Transactional
public ReservationResponse reserveTickets(...) {
    lock.tryLock(...);
    // DB operations
    lock.unlock(); // Transaction may not be committed yet!
}

// AFTER (fixed):
public ReservationResponse reserveTickets(...) {
    lock.tryLock(...);
    try {
        return doReserveInTransaction(request, user, ipAddress);
    } finally {
        lock.unlock();
    }
}

@Transactional
public ReservationResponse doReserveInTransaction(...) {
    // All DB operations here
}
```

**Severity:** 🔴 CRITICAL — Can cause double-booking under high concurrency

---

### 🔴 BUG-2: ReservationService — TicketTier Variable Shadowing

**File:** `auth/src/main/java/com/enterprise/auth/service/ReservationService.java:119-133`

**Issue:** On line 119, a `TicketTier tier` variable is declared inside the `else` block for general admission. But on line 133, `TicketTier tier = seatsToReserve.get(0).getTier()` is declared again OUTSIDE the if/else block. In the assigned-seating path (lines 109-116), the `tier` on line 119 is never set, so line 133 shadows it. However, line 155 uses `tier.getCurrency()` — this `tier` comes from `seatsToReserve.get(0).getTier()` which is fine, BUT there's a subtle issue: the `tier` on line 119 is fetched for validation but never used for anything. The actual `tier` used for `decrementAvailableQuantity` (line 134) comes from `seatsToReserve.get(0).getTier()`. This works but is confusing and fragile — if seats span multiple tiers, only the first seat's tier is decremented.

**Fix:** Refactor to handle multi-tier reservations properly, or at least add validation that all seats belong to the same tier.

**Severity:** 🟡 MEDIUM — Works for single-tier reservations but breaks if seats span tiers

---

### 🟡 BUG-3: QueueService — expireActiveEntries() is Global, Not Per-Event

**File:** `auth/src/main/java/com/enterprise/auth/service/QueueService.java:156`

**Issue:** `queueEntryRepository.expireActiveEntries(Instant.now())` expires ALL active entries across ALL events on every iteration of the per-event loop. This means if you have 5 events, the expire query runs 5 times per scheduler tick — the first call expires everything, and calls 2-5 are wasteful.

**Fix:** Move `expireActiveEntries()` BEFORE the event loop, execute it only once per tick:

```java
@Scheduled(...)
public void processQueueBatches() {
    // Expire globally ONCE before processing
    queueEntryRepository.expireActiveEntries(Instant.now());
    
    List<Event> events = eventRepository.findByStatusIn(...);
    for (Event event : events) {
        if (event.getQueueEnabled() == null || !event.getQueueEnabled()) continue;
        if (event.getAvailableTickets() <= 0) continue;
        processEventQueue(event); // Remove expireActiveEntries from here
    }
}
```

**Severity:** 🟡 MEDIUM — Performance waste, no functional bug

---

### 🟡 BUG-4: QueueService — joinQueue Allows Re-entry After EXPIRED/COMPLETED

**File:** `auth/src/main/java/com/enterprise/auth/service/QueueService.java:69-73`

**Issue:** When checking for existing queue entries, if `existing.isPresent()` and status IS `EXPIRED` or `COMPLETED`, the code falls through and creates a NEW entry. This is intentional behavior, BUT the old entry remains in the database, and the Redis ZSET may still contain the old user reference. The `QUEUE_ZSET_KEY` uses `userId` as the member, so `add()` on line 96 will just update the score — this is actually fine. However, the DB now has orphaned queue entries.

**Fix:** When re-joining, clean up the old entry or update it instead of creating a new one.

**Severity:** 🟢 LOW — Functional but creates data bloat

---

### 🔴 BUG-5: OpenApiConfig — Wrong Server URL

**File:** `auth/src/main/java/com/enterprise/auth/config/OpenApiConfig.java:45`

**Issue:** Development server URL is `http://localhost:8080` but the app runs on port `8081` (configured in `application-dev.yml`). Swagger "Try it out" feature will send requests to the wrong port.

**Fix:** Change to `http://localhost:8081` or make it dynamic using `@Value("${server.port:8080}")`.

**Severity:** 🟡 MEDIUM — Swagger UI broken for testing

---

### 🟡 BUG-6: PaymentService — longValueExact() Can Throw ArithmeticException

**File:** `auth/src/main/java/com/enterprise/auth/service/PaymentService.java:93`

**Issue:** `reservation.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValueExact()` throws `ArithmeticException` if the amount has more than 2 decimal places (e.g., $99.999). This would crash the payment flow with an unhandled exception.

**Fix:** Use `longValue()` with proper rounding, or `setScale(0, RoundingMode.HALF_UP).longValueExact()`.

**Severity:** 🟡 MEDIUM — Edge case that crashes payment

---

### 🟡 BUG-7: BookingController — Missing IP Forwarding Header

**File:** `auth/src/main/java/com/enterprise/auth/controller/BookingController.java:48`

**Issue:** Uses `httpRequest.getRemoteAddr()` directly instead of checking `X-Forwarded-For` header like `AuthenticationService` does. Behind a reverse proxy (Nginx, AWS ALB), this will always log `127.0.0.1`.

**Fix:** Extract the same `getClientIpAddress()` logic from `AuthenticationService` into a shared utility.

**Severity:** 🟢 LOW — Audit log inaccuracy only

---

## 2. Performance Issues

### 🔴 PERF-1: QueueService N+1 Query — Every 5 Seconds

**Observed in terminal logs.** The scheduled `processQueueBatches()` runs every 5 seconds and:
1. Queries ALL ON_SALE events with venue JOIN → 1 query
2. For EACH event (currently 5):
   - Runs `expireActiveEntries()` → 1 UPDATE query
   - Queries ALL WAITING entries for that event → 1 SELECT query
   - That's 2 queries × 5 events = 10 extra queries
3. Total: **11 SQL queries every 5 seconds**, even when no one is in any queue

**The terminal output confirms this** — hundreds of Hibernate queries scrolling by every few seconds.

**Fix:**
- Only query events that have `queue_enabled = true`
- Add a check: skip entirely if no users are in any queue (use a Redis flag)  
- Increase interval to 10-30 seconds for production
- Only run queue processing when there are actual WAITING entries
- Use a single batch query instead of per-event queries

---

### 🟡 PERF-2: SeatMapResponse Not Serializable for Redis Cache

**File:** `auth/src/main/java/com/enterprise/auth/service/SeatAvailabilityService.java:43`

**Issue:** `SeatMapResponse` is cached to Redis via `redisTemplate.opsForValue().set(cacheKey, response, CACHE_TTL)`. If `SeatMapResponse` doesn't implement `Serializable` or if the Redis serializer isn't configured for JSON, this will throw `SerializationException` at runtime.

**Fix:** Ensure `SeatMapResponse` and all inner classes implement `Serializable`, or configure `RedisTemplate` with `GenericJackson2JsonRedisSerializer`.

---

### 🟡 PERF-3: ReservationExpiryService — Missing Eager Fetch

**File:** `auth/src/main/java/com/enterprise/auth/service/ReservationExpiryService.java:34`

**Issue:** `findExpiredReservations()` likely returns `Reservation` entities with lazy-loaded `items` and `event`. The subsequent `releaseReservation()` accesses `reservation.getItems()` and `reservation.getEvent()`, triggering N+1 lazy loading for each expired reservation.

**Fix:** Use a custom query with `JOIN FETCH` to eagerly load items and event.

---

### 🟡 PERF-4: Missing Database Indexes

Based on the query patterns observed:
- `queue_entries(event_id, status)` — used in every scheduler tick, needs composite index
- `reservations(status, expires_at)` — used in expiry scheduler
- `seats(event_id, status)` — used in seat map queries
- `queue_entries(user_id, event_id)` — used in join/position checks

**Fix:** Add indexes in a new Flyway migration.

---

## 3. Swagger/OpenAPI Optimization Plan

### Current State
- `OpenApiConfig.java` has basic setup with wrong server URL
- Controllers have `@Tag`, `@Operation`, `@SecurityRequirement` annotations ✅
- Missing: response schema documentation, error response examples, parameter descriptions

### Improvements Needed
1. Fix server URL (port 8080 → 8081 or dynamic)
2. Add API groups/tags for logical organization  
3. Add `@ApiResponse` annotations with example payloads for all endpoints
4. Add request/response schema examples using `@Schema`
5. Add `@Parameter` descriptions for path variables and query params
6. Configure security scheme to exclude public endpoints from requiring auth in Swagger
7. Add API description to match ticket booking platform branding

---

## 4. Unit Test Plan

### Test Framework Stack
- **JUnit 5** (already in `pom.xml` via `spring-boot-starter-test`)
- **Mockito** (already in `spring-boot-starter-test`)
- **Testcontainers** PostgreSQL, Redis, Kafka (already in `pom.xml`)
- **Spring Security Test** (already in `pom.xml`)
- **H2** (already in `pom.xml` for lightweight tests)

### Test Files to Create

#### 4.1 ReservationServiceTest — CRITICAL
- `testReserveTickets_Success_AssignedSeating` — Happy path with specific seat IDs
- `testReserveTickets_Success_GeneralAdmission` — Happy path with quantity
- `testReserveTickets_EventNotOnSale_ThrowsException`
- `testReserveTickets_UserExceedsLimit_ThrowsException`
- `testReserveTickets_ExceedsMaxSeats_ThrowsException`
- `testReserveTickets_SeatsUnavailable_ThrowsException`
- `testReserveTickets_InsufficientSeats_ThrowsException`
- `testReserveTickets_LockTimeout_ThrowsException`
- `testReserveTickets_OptimisticLockFailure_ThrowsException`
- `testCancelReservation_Success`
- `testCancelReservation_NotOwner_ThrowsForbidden`
- `testCancelReservation_NotPending_ThrowsException`
- `testConfirmReservation_Success_UpdatesSeatToSold`
- `testConfirmReservation_SoldOut_UpdatesEventStatus`
- `testReleaseReservation_RestoresAvailability`

#### 4.2 QueueServiceTest
- `testJoinQueue_Success`
- `testJoinQueue_AlreadyInQueue_ReturnsExisting`
- `testJoinQueue_EventNotAcceptingQueue_ThrowsException`
- `testGetQueuePosition_Success`
- `testGetQueuePosition_NotInQueue_ThrowsException`
- `testIsQueueTokenActive_ActiveToken_ReturnsTrue`
- `testIsQueueTokenActive_ExpiredToken_ReturnsFalse`
- `testProcessQueueBatches_ActivatesWaitingEntries`
- `testProcessQueueBatches_SkipsNonQueueEvents`
- `testCompleteQueueEntry_RemovesFromRedis`

#### 4.3 PaymentServiceTest
- `testInitiatePayment_Success_CreatesStripeIntent`
- `testInitiatePayment_NotOwner_ThrowsForbidden`
- `testInitiatePayment_NotPending_ThrowsException`
- `testInitiatePayment_Expired_ThrowsGone`
- `testInitiatePayment_AlreadyProcessing_ThrowsConflict`
- `testHandleStripeWebhook_PaymentSucceeded_ConfirmsReservation`
- `testHandleStripeWebhook_PaymentFailed_UpdatesStatus`
- `testHandleStripeWebhook_InvalidSignature_ThrowsException`
- `testGetPaymentByReservation_Success`
- `testGetPaymentByReservation_NotOwner_ThrowsForbidden`

#### 4.4 AuthenticationServiceTest
- `testLogin_Success_ReturnsTokens`
- `testLogin_InvalidCredentials_ThrowsException`
- `testLogin_EmailNotVerified_ThrowsException`
- `testLogin_AccountLocked_ThrowsException`
- `testLogin_MfaEnabled_ReturnsMfaToken`
- `testLogin_MfaEnabled_TrustedDevice_SkipsMfa`
- `testVerifyMfa_Success_ReturnsTokens`
- `testVerifyMfa_InvalidCode_ThrowsException`
- `testRegister_Success`
- `testRegister_DuplicateEmail_ThrowsException`
- `testRegister_PasswordMismatch_ThrowsException`
- `testRefreshToken_Success_RotatesToken`
- `testRefreshToken_InvalidToken_ThrowsException`
- `testRefreshToken_BlacklistedToken_ThrowsException`
- `testLogout_Success_BlacklistsToken`
- `testVerifyEmail_Success`
- `testVerifyEmail_AlreadyUsed_ThrowsException`
- `testVerifyEmail_Expired_ThrowsException`

#### 4.5 EventServiceTest
- `testGetEvent_Success`
- `testGetEvent_NotFound_ThrowsException`
- `testListEvents_ReturnsPublishedAndOnSale`
- `testSearchEvents_ByNameOrArtist`
- `testCreateEvent_Success`
- `testAddTicketTier_Success_UpdatesEventTotals`
- `testAddTicketTier_NonDraftEvent_ThrowsException`
- `testPublishEvent_Success`
- `testPublishEvent_NoTiers_ThrowsException`
- `testOpenSales_Success`

#### 4.6 Concurrency Integration Test
- `testConcurrentReservations_OnlyOneSucceeds` — 10 threads try to reserve the same seat
- `testConcurrentReservations_DifferentSeats_AllSucceed` — 10 threads reserve different seats
- `testConcurrentQueueJoin_UniquePositions` — 100 threads join queue, all get unique positions
- `testReservationExpiry_SeatsReleased` — Create reservation, wait for expiry, verify seats available

---

## 5. Concurrency & High-Load Analysis

### What's Good ✅
- Redisson distributed locks prevent concurrent access to the same event+tier
- `FOR UPDATE` pessimistic locking on seats prevents database-level races
- Optimistic locking (`@Version`) on TicketTier provides additional safety
- Atomic decrement queries for availability counts

### What Needs Fixing ❌
1. **Lock-Transaction boundary issue** (BUG-1) — The distributed lock is released before the transaction commits
2. **No lease time on locks** — `tryLock(timeout, TimeUnit)` only has wait timeout, no lease/hold timeout. If a thread crashes while holding the lock, it could be held until Redisson's default 30-second watchdog expires
3. **Queue position counter** — Redis `INCR` is atomic, but if the subsequent DB save fails, the counter is already incremented, creating gaps in positions
4. **Reservation expiry scheduler** — No distributed lock on the scheduler itself. In a multi-instance deployment, multiple instances will process the same expired reservations simultaneously

### Recommendations for Taylor Swift Scale
- Add `@SchedulerLock` (ShedLock) for distributed scheduler coordination
- Add a Redis-based lock lease time: `lock.tryLock(waitTime, leaseTime, unit)`
- Consider using Redis Lua scripts for atomic queue operations instead of ZSET + DB hybrid
- Add connection pooling for Redis (Redisson already handles this)
- Set up read replicas for read-heavy seat map queries

---

## 6. Architecture Diagram

```mermaid
flowchart TD
    A[User Browser] -->|REST API| B[Spring Boot Backend :8081]
    A -->|WebSocket STOMP| C[SockJS Endpoint /ws/tickets]
    
    B --> D[PostgreSQL :5432]
    B --> E[Redis :6379]
    B --> F[Kafka :9092]
    
    subgraph Scheduled Tasks
        G[QueueService.processQueueBatches - every 5s]
        H[ReservationExpiryService.expireReservations - every 30s]
    end
    
    G -->|N+1 PERF ISSUE| D
    H --> D
    
    subgraph Critical Booking Flow
        I[Join Queue] --> J[Wait for Activation]
        J --> K[Select Seats]
        K -->|Distributed Lock| L[Reserve Tickets]
        L -->|10 min timer| M[Stripe Payment]
        M -->|Webhook| N[Confirm Reservation]
    end
    
    L -->|BUG: Lock+TX conflict| E
    
    subgraph Kafka Topics
        O[ticket-reservations]
        P[ticket-payments]
        Q[ticket-notifications]
    end
    
    F --> O
    F --> P
    F --> Q
```

---

## 7. Implementation Priority

| Priority | Task | Impact |
|----------|------|--------|
| 1 | Fix BUG-1: Lock-Transaction boundary in ReservationService | Prevents double-booking |
| 2 | Fix PERF-1: QueueService N+1 polling | Stops hundreds of wasted queries/second |
| 3 | Fix BUG-5: OpenApiConfig server URL | Swagger UI works correctly |
| 4 | Write ReservationService unit tests | Validates critical path |
| 5 | Fix BUG-6: PaymentService BigDecimal rounding | Prevents payment crashes |
| 6 | Write remaining unit tests | Full test coverage |
| 7 | Add missing database indexes | Query performance |
| 8 | Write concurrency integration tests | Validates high-load behavior |
| 9 | Enhance Swagger annotations | API documentation quality |
| 10 | Fix remaining LOW-severity bugs | Code quality |
