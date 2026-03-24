# Project Review: Enterprise Auth + Ticket Booking Platform

> **Review Date:** 2026-02-09  
> **Project:** `com.enterprise:auth-service:1.0.0`  
> **Stack:** Spring Boot 3.2.5 / Java 17 / PostgreSQL / Redis / Kafka / Stripe

---

## 1. Overall Assessment

The project is a well-structured **enterprise-grade authentication system** that has been extended with a **high-concurrency ticket booking platform**. The existing auth system (JWT, OAuth2, MFA, device management) and the core booking system (reservations, payments, queues) are **solid and production-quality**.

However, there is one **critical issue**: the Dynamic Pricing feature (Phase 5 of the booking platform upgrade) has been **partially started but not completed**. The migration script exists but the Java source files are missing.

---

## 2. What's Working Well ✅

### 2.1 Authentication System
- **JWT with RSA keys** (prod) / symmetric secret (dev) — proper separation
- **MFA/TOTP** with QR code generation, backup codes
- **OAuth2** (Google, Microsoft) with proper provider configs
- **Brute-force protection** with progressive lockout
- **Device management** with per-user device limits
- **Email verification** with token expiry
- **Password policies** (Passay-based: length, complexity, history)
- **Audit logging** for security events

### 2.2 Ticket Booking System
- **Distributed locking** via Redisson to prevent double-booking
- **Pessimistic + optimistic locking** on seats and ticket tiers — well-designed concurrency control
- **Virtual queue** using Redis Sorted Sets for O(1) position lookups
- **Real-time seat maps** with Redis cache + WebSocket broadcasts
- **Stripe payment integration** with PaymentIntent + webhook handling
- **Reservation expiry scheduler** that auto-releases expired seats
- **Kafka event streaming** for async notification processing

### 2.3 Infrastructure
- **Docker Compose** with Postgres, Redis, Kafka (KRaft mode), MailHog
- **Flyway migrations** (V1–V12) — well-structured schema evolution
- **Health checks** on all containers
- **Profile-based config** (dev, prod, test)
- **OpenAPI/Swagger** documentation
- **Actuator** with Prometheus metrics

### 2.4 Code Quality
- Consistent use of **Lombok** (`@Builder`, `@Data`, `@RequiredArgsConstructor`)
- Clean **DTO separation** (request/response objects)
- Proper **`@Transactional`** usage (read-only where appropriate)
- Meaningful **exception hierarchy** with `GlobalExceptionHandler`
- Good **JavaDoc** and inline comments on critical paths

---

## 3. Critical Issues 🔴

### 3.1 Missing Dynamic Pricing Files (BROKEN BUILD)

The VSCode tabs show the following files were being edited, but **none of them exist on disk**:

| Missing File | Expected Location |
|---|---|
| `PricingController.java` | `controller/` |
| `DemandSignalCollector.java` | `service/pricing/` |
| `PricingRuleType.java` | `entity/enums/` |
| `PricingRule.java` | `entity/` |
| `PriceHistory.java` | `entity/` |
| `PriceLock.java` | `entity/` |
| `PricingRuleRepository.java` | `repository/` |
| `PriceHistoryRepository.java` | `repository/` |
| `PriceLockRepository.java` | `repository/` |
| `CreatePricingRuleRequest.java` | `dto/request/` |
| `PriceLockRequest.java` | `dto/request/` |
| `PricingRuleResponse.java` | `dto/response/` |
| `DynamicPriceResponse.java` | `dto/response/` |
| `PriceLockResponse.java` | `dto/response/` |
| `PriceHistoryResponse.java` | `dto/response/` |
| `DynamicPricingService.java` | `service/` (not in tabs but planned) |
| `PricingRuleEngine.java` | `service/pricing/` (planned) |
| `PriceCalculator.java` | `service/pricing/` (planned) |

**Impact:** The migration [`V12__dynamic_pricing_schema.sql`](src/main/resources/db/migration/V12__dynamic_pricing_schema.sql) **will run successfully** and create the DB tables (`pricing_rules`, `price_history`, `price_locks`), but there are **no JPA entities** mapped to them. This means:
- `ddl-auto: validate` in production will likely **fail** since Hibernate won't know about these tables (though it only validates entities it knows about, so it may pass)
- The tables exist but are **completely unused** — dead schema

### 3.2 Kafka Topic for Pricing Missing

[`KafkaConfig.java`](src/main/java/com/enterprise/auth/config/KafkaConfig.java:29) defines 4 topics but is missing the `ticket.pricing` topic that would be needed for the pricing engine's price change events.

---

## 4. Moderate Issues 🟡

### 4.1 SeatRepository `findAvailableSeatsForUpdate` Pagination Bug

In [`SeatRepository.java:44-47`](src/main/java/com/enterprise/auth/repository/SeatRepository.java:44), the general admission query accepts a `count` parameter but **JPQL doesn't support LIMIT via parameters**. The method signature has `@Param("count") int count` but the query doesn't use it. This means **all** available seats are fetched and locked, not just the requested count.

The calling code in [`ReservationService.java:120`](src/main/java/com/enterprise/auth/service/ReservationService.java:120) does `findAvailableSeatsForUpdate(eventId, tierId, requestedCount)` and then checks `seatsToReserve.size() < requestedCount`, so it works functionally but is **inefficient** — it locks more rows than needed under pessimistic write lock, increasing contention.

**Fix:** Use `Pageable.ofSize(count)` or a native query with `LIMIT`.

### 4.2 `application-dev.yml` Uses `ddl-auto: update` But Main Uses `validate`

[`application-dev.yml:6`](src/main/resources/application-dev.yml:6) sets `ddl-auto: update` which will **conflict** with Flyway migrations. Hibernate's `update` may create duplicate constraints/indexes or alter tables in unexpected ways. Should be `validate` or `none` when using Flyway.

### 4.3 `ReservationExpiryService` Sets Status Twice

In [`ReservationExpiryService.java:43`](src/main/java/com/enterprise/auth/service/ReservationExpiryService.java:43), the service sets `reservation.setStatus(ReservationStatus.EXPIRED)`, but then calls `reservationService.releaseReservation()` which sets it to `ReservationStatus.CANCELLED` at [`ReservationService.java:273`](src/main/java/com/enterprise/auth/service/ReservationService.java:273). The final status will be `CANCELLED`, not `EXPIRED` — which loses the semantic distinction.

### 4.4 Security: Pricing Endpoints Not in SecurityConfig

The [`SecurityConfig.java`](src/main/java/com/enterprise/auth/config/SecurityConfig.java:55) `PUBLIC_ENDPOINTS` array doesn't include any `/api/v1/pricing/**` paths. When the pricing controller is implemented, public GET endpoints (price lookup) need to be added, and admin POST/PUT/DELETE endpoints need role restrictions.

### 4.5 No `@Transactional(readOnly = true)` on `findByIdWithDetails`

The [`ReservationRepository.findByIdWithDetails()`](src/main/java/com/enterprise/auth/repository/ReservationRepository.java:20) query uses `JOIN FETCH` but the calling code in `cancelReservation` and `confirmReservation` fetches the items lazily. The `findByIdWithDetails` doesn't fetch items — it only fetches `event` and `user`. If `reservation.getItems()` is accessed later, it will trigger a **LazyInitializationException** if the session is closed, or an N+1 query if it's open.

### 4.6 Docker Compose: `auth-service` Doesn't Depend on Kafka

In [`docker-compose.yml:82`](docker-compose.yml:82), the `auth-service` depends on `postgres` and `redis` but **not `kafka`**. Since the service uses Kafka, it may fail to connect on startup.

---

## 5. Minor Issues 🟢

### 5.1 Unused `TicketProperties` in `EventService`
[`EventService.java:38`](src/main/java/com/enterprise/auth/service/EventService.java:38) injects `TicketProperties` but only uses `getMaxSeatsPerReservation()` once. Consider using a constant or reading from the event entity directly.

### 5.2 Redis Password Mismatch
[`application.yml:40`](src/main/resources/application.yml:40) defaults `REDIS_PASSWORD` to empty, but [`docker-compose.yml:22`](docker-compose.yml:22) sets it to `redis_password`. The dev profile correctly overrides it, but running without the dev profile will fail to authenticate to Redis.

### 5.3 `sumTicketCountByUserAndEvent` Returns `int` but `existingCount` is `long`
In [`ReservationService.java:75`](src/main/java/com/enterprise/auth/service/ReservationService.java:75), `existingCount` is a `long` (from the service layer), but [`ReservationRepository.java:39`](src/main/java/com/enterprise/auth/repository/ReservationRepository.java:39) returns `int`. The comparison at line 84 works due to auto-widening, but the types should be consistent.

### 5.4 Missing `common-passwords.txt` Resource
[`SecurityProperties.java:57`](src/main/java/com/enterprise/auth/config/properties/SecurityProperties.java:57) references `classpath:common-passwords.txt` but this file doesn't appear in the project structure.

### 5.5 JVM Crash Logs Should Be Gitignored
Multiple `hs_err_pid*.log` and `replay_pid*.log` files are in the project root — these are JVM crash/replay logs and should be in `.gitignore`.

---

## 6. Architecture Diagram

```mermaid
flowchart TB
    subgraph Existing - Working
        AC[AuthController]
        BC[BookingController]
        EC[EventController]
        PC[PaymentController]
        QC[QueueController]
        MC[MfaController]
        DC[DeviceController]
        UC[UserController]
    end

    subgraph Planned - NOT Implemented
        PRC[PricingController]
        style PRC fill:#ff6b6b,color:#fff
        DPS[DynamicPricingService]
        style DPS fill:#ff6b6b,color:#fff
        PRE[PricingRuleEngine]
        style PRE fill:#ff6b6b,color:#fff
        DSC[DemandSignalCollector]
        style DSC fill:#ff6b6b,color:#fff
    end

    subgraph Services - Working
        AS[AuthenticationService]
        RS[ReservationService]
        PS[PaymentService]
        QS[QueueService]
        ES[EventService]
        SAS[SeatAvailabilityService]
        RES[ReservationExpiryService]
    end

    subgraph Infrastructure - Working
        PG[(PostgreSQL)]
        RD[(Redis)]
        KF[Kafka]
        WS[WebSocket]
        ST[Stripe]
    end

    subgraph DB Schema
        V1[V1-V9: Auth Schema]
        V10[V10-V11: Booking Schema]
        V12[V12: Pricing Schema - tables created but unused]
        style V12 fill:#ffa500,color:#fff
    end

    AC --> AS
    BC --> RS
    EC --> ES
    PC --> PS
    QC --> QS

    RS --> RD
    RS --> KF
    RS --> SAS
    SAS --> WS
    PS --> ST
    QS --> RD
    QS --> WS

    PRC -.-> DPS
    DPS -.-> PRE
    DPS -.-> DSC
```

---

## 7. Recommended Actions

### Must Fix Before Running
1. **Decide on V12 migration**: Either implement the dynamic pricing feature files OR remove/revert `V12__dynamic_pricing_schema.sql` to avoid dead schema
2. **Fix `ddl-auto: update` in dev profile** → change to `validate` to avoid conflicts with Flyway
3. **Add Kafka dependency in Docker Compose** for `auth-service`

### Should Fix
4. **Fix SeatRepository pagination bug** — use native query with LIMIT or Pageable
5. **Fix ReservationExpiryService status override** — EXPIRED vs CANCELLED distinction
6. **Add items fetch to `findByIdWithDetails`** — prevent lazy loading issues
7. **Add `common-passwords.txt`** or remove the reference
8. **Add `.gitignore` entries** for `hs_err_pid*.log`, `replay_pid*.log`

### For Dynamic Pricing Implementation
9. Create all 15+ missing Java files per the plan in [`booking-platform-upgrade.md`](plans/booking-platform-upgrade.md)
10. Add `ticket.pricing` Kafka topic to [`KafkaConfig.java`](src/main/java/com/enterprise/auth/config/KafkaConfig.java)
11. Add pricing endpoints to [`SecurityConfig.java`](src/main/java/com/enterprise/auth/config/SecurityConfig.java) public/admin paths
12. Add pricing configuration to [`application.yml`](src/main/resources/application.yml)
