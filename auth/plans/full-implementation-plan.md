# Full Implementation & Testing Plan

> **Date:** 2026-02-09  
> **Backend:** `c:/project/lamquenjava/auth` (Spring Boot 3.2.5 / Java 17)  
> **Frontend:** `C:/project/lamquenjava/auth-frontend` (React 19 / Vite 7 / TailwindCSS 4)

---

## Overview

This plan covers three major workstreams:
1. **Backend Bug Fixes** — Fix all issues identified in the project review
2. **Backend Dynamic Pricing Feature** — Implement all missing Java files for V12 schema
3. **Backend Swagger Enhancement** — Add comprehensive OpenAPI annotations to booking controllers
4. **Frontend Testing** — Verify all pages and flows work end-to-end
5. **Integration Testing** — Full Swagger UI testing of every endpoint

---

## Architecture Overview

```mermaid
flowchart LR
    subgraph Frontend
        LP[LoginPage]
        RP[RegisterPage]
        DP[DashboardPage]
        EP[EventsPage]
        EDP[EventDetailPage]
        CP[CheckoutPage]
        QP[QueuePage]
        MTP[MyTicketsPage]
        SP[SecurityPage]
        DVP[DevicesPage]
    end

    subgraph Backend Controllers
        AC[AuthController]
        EC[EventController]
        BC[BookingController]
        PC[PaymentController]
        QC[QueueController]
        PRC[PricingController - NEW]
        MC[MfaController]
        DC[DeviceController]
        UC[UserController]
    end

    subgraph Services
        AS[AuthenticationService]
        ES[EventService]
        RS[ReservationService]
        PS[PaymentService]
        QS[QueueService]
        DPS[DynamicPricingService - NEW]
        SAS[SeatAvailabilityService]
    end

    subgraph Infrastructure
        PG[(PostgreSQL)]
        RD[(Redis)]
        KF[Kafka]
        WS[WebSocket/STOMP]
        ST[Stripe]
    end

    LP --> AC
    EP --> EC
    EDP --> EC
    EDP --> BC
    EDP --> QC
    CP --> PC
    QP --> QC
    MTP --> BC
    SP --> MC
    DVP --> DC

    EC --> ES
    BC --> RS
    PC --> PS
    QC --> QS
    PRC --> DPS

    RS --> RD
    RS --> KF
    QS --> RD
    QS --> WS
    PS --> ST
    SAS --> RD
    SAS --> WS
    DPS --> RD
    DPS --> KF
```

---

## Phase 1: Backend Bug Fixes

### 1.1 Fix SeatRepository Pagination Bug
- **File:** [`SeatRepository.java:44-48`](src/main/java/com/enterprise/auth/repository/SeatRepository.java:44)
- **Problem:** `findAvailableSeatsForUpdate` accepts `count` param but JPQL doesn't use `LIMIT`. All available seats get locked under pessimistic write lock.
- **Fix:** Add `Pageable` parameter and use `PageRequest.of(0, count)` in the calling service, OR convert to native query with `LIMIT :count`

### 1.2 Fix `application-dev.yml` ddl-auto Conflict
- **File:** [`application-dev.yml:6`](src/main/resources/application-dev.yml:6)
- **Problem:** `ddl-auto: update` conflicts with Flyway migrations
- **Fix:** Change to `ddl-auto: validate` or `none`

### 1.3 Fix ReservationExpiryService Status Override
- **File:** [`ReservationExpiryService.java:43`](src/main/java/com/enterprise/auth/service/ReservationExpiryService.java:43)
- **Problem:** Sets status to `EXPIRED` but `releaseReservation()` overrides to `CANCELLED`
- **Fix:** Add `releaseExpiredReservation()` method to `ReservationService` that sets `EXPIRED` status, or pass desired status as parameter

### 1.4 Fix Docker Compose Kafka Dependency
- **File:** [`docker-compose.yml:82`](docker-compose.yml:82)
- **Problem:** `auth-service` depends on `postgres` and `redis` but not `kafka`
- **Fix:** Add `kafka` to `depends_on` with health check

### 1.5 Fix ReservationRepository JOIN FETCH
- **File:** [`ReservationRepository.java:20`](src/main/java/com/enterprise/auth/repository/ReservationRepository.java:20)
- **Problem:** `findByIdWithDetails` only fetches `event` and `user`, not `items` — risk of LazyInitializationException
- **Fix:** Add `LEFT JOIN FETCH r.items` to the JPQL query

### 1.6 Fix Redis Password Mismatch
- **File:** [`application.yml:40`](src/main/resources/application.yml:40)
- **Problem:** Default Redis password is empty but docker-compose sets `redis_password`
- **Fix:** Set default to `redis_password` to match docker-compose

### 1.7 Add .gitignore Entries
- **Files:** `hs_err_pid*.log`, `replay_pid*.log`
- **Fix:** Add JVM crash logs to `.gitignore`

---

## Phase 2: Dynamic Pricing Feature Implementation

All files map to the existing [`V12__dynamic_pricing_schema.sql`](src/main/resources/db/migration/V12__dynamic_pricing_schema.sql) migration tables: `pricing_rules`, `price_history`, `price_locks`.

### 2.1 Entities (3 files)
| File | Maps To |
|------|---------|
| `entity/PricingRule.java` | `pricing_rules` table |
| `entity/PriceHistory.java` | `price_history` table |
| `entity/PriceLock.java` | `price_locks` table |

### 2.2 Enum (1 file)
| File | Purpose |
|------|---------|
| `entity/enums/PricingRuleType.java` | Enum: `DEMAND_BASED`, `TIME_BASED`, `INVENTORY_BASED`, `SURGE` |

### 2.3 Repositories (3 files)
| File | Purpose |
|------|---------|
| `repository/PricingRuleRepository.java` | CRUD + find by event/tier, active rules |
| `repository/PriceHistoryRepository.java` | Price change audit trail queries |
| `repository/PriceLockRepository.java` | Lock management for guaranteed pricing |

### 2.4 DTOs (6 files)

**Requests:**
| File | Purpose |
|------|---------|
| `dto/request/CreatePricingRuleRequest.java` | Create/update pricing rule |
| `dto/request/PriceLockRequest.java` | Lock a price for a user |

**Responses:**
| File | Purpose |
|------|---------|
| `dto/response/PricingRuleResponse.java` | Rule details |
| `dto/response/DynamicPriceResponse.java` | Calculated price with breakdown |
| `dto/response/PriceLockResponse.java` | Lock confirmation with token |
| `dto/response/PriceHistoryResponse.java` | Price change history entry |

### 2.5 Services (3 files)
| File | Purpose |
|------|---------|
| `service/DynamicPricingService.java` | Main orchestrator: calculate price, apply rules, manage locks |
| `service/pricing/PricingRuleEngine.java` | Rule evaluation engine: evaluates all rule types |
| `service/pricing/DemandSignalCollector.java` | Collects demand signals: sales velocity, queue depth, time-to-event |

### 2.6 Controller (1 file)
| File | Purpose |
|------|---------|
| `controller/PricingController.java` | REST API: get price, lock price, CRUD rules (admin) |

### 2.7 Configuration Updates
- **KafkaConfig.java** — Add `ticket.pricing` topic
- **SecurityConfig.java** — Add public GET endpoints for pricing, admin POST/PUT/DELETE
- **CommonApiResponses.java** — Add `@BookingEndpoint` composite annotation for booking controllers

### 2.8 Dynamic Pricing Flow

```mermaid
sequenceDiagram
    participant User
    participant PricingController
    participant DynamicPricingService
    participant PricingRuleEngine
    participant DemandSignalCollector
    participant Redis
    participant DB

    User->>PricingController: GET /pricing/events/{id}/tiers/{tierId}
    PricingController->>DynamicPricingService: calculatePrice
    DynamicPricingService->>DB: Load active pricing rules
    DynamicPricingService->>DemandSignalCollector: collectSignals
    DemandSignalCollector->>Redis: Get sales velocity from cache
    DemandSignalCollector->>DB: Get queue depth + inventory
    DemandSignalCollector-->>DynamicPricingService: DemandSignals
    DynamicPricingService->>PricingRuleEngine: evaluate rules with signals
    PricingRuleEngine-->>DynamicPricingService: price adjustments
    DynamicPricingService->>DB: Save to price_history
    DynamicPricingService-->>PricingController: DynamicPriceResponse
    PricingController-->>User: calculated price + breakdown

    User->>PricingController: POST /pricing/lock
    PricingController->>DynamicPricingService: lockPrice
    DynamicPricingService->>DB: Create price_lock entry
    DynamicPricingService-->>PricingController: PriceLockResponse with token
    PricingController-->>User: lock token valid for N minutes
```

---

## Phase 3: Backend Swagger Enhancement

### Current State
| Controller | `@Tag` | `@Operation` | `@ApiResponse` | Composite Annotations | Status |
|-----------|--------|--------------|----------------|----------------------|--------|
| [`AuthController`](src/main/java/com/enterprise/auth/controller/AuthController.java:39) | ✅ | ✅ Full | ✅ Full with examples | ✅ `@LoginResponses`, `@PublicEndpoint`, etc. | **Complete** |
| [`MfaController`](src/main/java/com/enterprise/auth/controller/MfaController.java:35) | ✅ | ✅ Full | ✅ Full with examples | ✅ `@AuthenticatedEndpoint`, `@MfaResponses` | **Complete** |
| [`DeviceController`](src/main/java/com/enterprise/auth/controller/DeviceController.java:39) | ✅ | ✅ Full | ✅ Full with examples | ✅ `@DeviceEndpoint` | **Complete** |
| [`UserController`](src/main/java/com/enterprise/auth/controller/UserController.java:28) | ✅ | ✅ Basic | ❌ Missing | ❌ None | **Needs Enhancement** |
| [`EventController`](src/main/java/com/enterprise/auth/controller/EventController.java:38) | ✅ | ✅ Basic | ❌ Missing | ❌ None | **Needs Enhancement** |
| [`BookingController`](src/main/java/com/enterprise/auth/controller/BookingController.java:35) | ❌ | ❌ None | ❌ None | ❌ None | **Needs Full Addition** |
| [`PaymentController`](src/main/java/com/enterprise/auth/controller/PaymentController.java:32) | ✅ | ✅ Basic | ❌ Missing | ❌ None | **Needs Enhancement** |
| [`QueueController`](src/main/java/com/enterprise/auth/controller/QueueController.java:31) | ✅ | ✅ Basic | ❌ Missing | ❌ None | **Needs Enhancement** |
| `PricingController` (NEW) | — | — | — | — | **To Create** |

### 3.1 Add Swagger to BookingController
- Add `@Tag(name = "Bookings")`
- Add `@Operation` with summary/description to all 4 endpoints
- Add `@ApiResponse` with response codes 200/201, 400, 401, 404, 409
- Add response examples for `ReservationResponse`
- Add `@SecurityRequirement(name = "Bearer Authentication")`

### 3.2 Enhance EventController
- Add `@ApiResponse` annotations with examples for all public/admin endpoints
- Add composite annotations `@PublicEndpoint` for GET endpoints
- Add `@AuthenticatedEndpoint` for admin endpoints
- Add response examples for `EventResponse`, `TicketTierResponse`, `SeatMapResponse`

### 3.3 Enhance PaymentController
- Add `@ApiResponse` with detailed response codes (200, 400, 401, 404)
- Add response examples for `PaymentResponse`
- Add composite annotations

### 3.4 Enhance QueueController
- Add `@ApiResponse` with response codes
- Add response examples for `QueuePositionResponse`

### 3.5 Enhance UserController
- Add `@SecurityRequirement(name = "Bearer Authentication")`
- Add `@ApiResponse` with response codes
- Add composite annotations

### 3.6 Create PricingController with Full Swagger
- Full `@Tag`, `@Operation`, `@ApiResponse` with examples
- Use composite annotations for admin vs public endpoints

### 3.7 Add BookingEndpoint Composite Annotation
- **File:** [`CommonApiResponses.java`](src/main/java/com/enterprise/auth/config/swagger/CommonApiResponses.java:18)
- Add `@BookingEndpoint` for booking-specific responses (400, 401, 404, 409 conflict)

---

## Phase 4: Frontend Testing

### Frontend Pages Inventory

| Page | Route | API Dependencies | Status |
|------|-------|-----------------|--------|
| [`LoginPage`](C:/project/lamquenjava/auth-frontend/src/pages/LoginPage.tsx:21) | `/login` | `POST /auth/login` | ✅ Built |
| [`RegisterPage`](C:/project/lamquenjava/auth-frontend/src/pages/RegisterPage.tsx) | `/register` | `POST /auth/register` | ✅ Built |
| [`MfaVerifyPage`](C:/project/lamquenjava/auth-frontend/src/pages/MfaVerifyPage.tsx) | `/mfa-verify` | `POST /auth/verify-mfa` | ✅ Built |
| [`ForgotPasswordPage`](C:/project/lamquenjava/auth-frontend/src/pages/ForgotPasswordPage.tsx) | `/forgot-password` | `POST /auth/forgot-password` | ✅ Built |
| [`ResetPasswordPage`](C:/project/lamquenjava/auth-frontend/src/pages/ResetPasswordPage.tsx) | `/reset-password` | `POST /auth/reset-password` | ✅ Built |
| [`EmailVerifyPage`](C:/project/lamquenjava/auth-frontend/src/pages/EmailVerifyPage.tsx) | `/verify-email` | `GET /auth/verify-email` | ✅ Built |
| [`DashboardPage`](C:/project/lamquenjava/auth-frontend/src/pages/DashboardPage.tsx:11) | `/dashboard` | `GET /devices`, `GET /mfa/status` | ✅ Built |
| [`SecurityPage`](C:/project/lamquenjava/auth-frontend/src/pages/SecurityPage.tsx:20) | `/security` | `POST /auth/change-password`, MFA APIs | ✅ Built |
| [`DevicesPage`](C:/project/lamquenjava/auth-frontend/src/pages/DevicesPage.tsx) | `/devices` | `GET/DELETE /devices` | ✅ Built |
| [`ProfilePage`](C:/project/lamquenjava/auth-frontend/src/pages/ProfilePage.tsx) | `/profile` | `GET /users/me` | ✅ Built |
| [`EventsPage`](C:/project/lamquenjava/auth-frontend/src/pages/EventsPage.tsx:23) | `/events` | `GET /events`, `GET /events/search` | ✅ Built |
| [`EventDetailPage`](C:/project/lamquenjava/auth-frontend/src/pages/EventDetailPage.tsx:21) | `/events/:id` | `GET /events/:id`, tiers, seats, WebSocket | ✅ Built |
| [`CheckoutPage`](C:/project/lamquenjava/auth-frontend/src/pages/CheckoutPage.tsx:14) | `/checkout/:id` | `GET /bookings/:id`, `POST /payments/initiate` | ✅ Built |
| [`QueuePage`](C:/project/lamquenjava/auth-frontend/src/pages/QueuePage.tsx:14) | `/queue/:eventId` | `GET /queue/position`, WebSocket | ✅ Built |
| [`MyTicketsPage`](C:/project/lamquenjava/auth-frontend/src/pages/MyTicketsPage.tsx:17) | `/my-tickets` | `GET /bookings` | ✅ Built |

### 4.1 Test Auth Flow
- Register new user → verify email → login → dashboard
- Login with wrong credentials → error message
- Login with MFA enabled → MFA verify page → TOTP entry → dashboard
- Forgot password → email → reset password → login with new password
- OAuth2 login (Google/Microsoft) redirect flow
- Logout → redirect to login
- Token refresh (let access token expire, verify seamless refresh)

### 4.2 Test Dashboard & Account
- Dashboard loads with account status, MFA status, device count
- Security page: change password (validates old password, strength rules)
- Security page: enable MFA → QR code → confirm with TOTP → enabled
- Security page: disable MFA → confirm with TOTP → disabled
- Devices page: list devices, remove device, remove all other devices, trust device
- Profile page: view user info

### 4.3 Test Event Flow
- Events page: list events with pagination
- Events page: search events by name
- Event detail: view event info, venue, ticket tiers, seat map
- Event detail: select tier → quantity → reserve → redirect to checkout
- Event detail: seat map → select seats → reserve with seat IDs → checkout
- Event detail: sold out event → shows sold out badge
- Event detail: queue-enabled event → join queue → queue page

### 4.4 Test Booking & Payment Flow
- Checkout page: countdown timer shows remaining reservation time
- Checkout page: initiate payment → Stripe PaymentIntent created
- Checkout page: cancel reservation → seats released
- Checkout page: reservation expires → redirect with error
- My Tickets: list all reservations grouped by status
- My Tickets: pending → click → goes to checkout
- My Tickets: confirmed → click → goes to event detail

### 4.5 Test Queue Flow
- Queue page: shows position, ahead count, total in queue
- Queue page: estimated wait time
- Queue page: real-time WebSocket updates (position changes)
- Queue page: status changes to ACTIVE → "It's your turn" with redirect button
- Queue page: leave queue button

### 4.6 Test Real-time Features
- WebSocket connection established on event detail page
- Seat status updates in real-time when other users reserve/cancel
- Queue position updates via WebSocket
- Booking status notifications

---

## Phase 5: Backend Swagger Testing

### 5.1 Start Infrastructure
```
docker-compose up -d postgres redis kafka
```

### 5.2 Start Backend
```
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### 5.3 Access Swagger UI
- URL: `http://localhost:8080/swagger-ui.html`
- Verify all controller tags are visible and organized

### 5.4 Test Auth Endpoints via Swagger
| Endpoint | Method | Test |
|----------|--------|------|
| `/api/v1/auth/register` | POST | Register with valid data, verify 201 |
| `/api/v1/auth/register` | POST | Register duplicate email, verify 409 |
| `/api/v1/auth/login` | POST | Login with valid creds, get tokens |
| `/api/v1/auth/login` | POST | Login wrong password, verify 401 |
| `/api/v1/auth/verify-mfa` | POST | Verify MFA code after login |
| `/api/v1/auth/refresh-token` | POST | Refresh with valid refresh token |
| `/api/v1/auth/verify-email` | GET | Verify with token from email |
| `/api/v1/auth/forgot-password` | POST | Request password reset |
| `/api/v1/auth/reset-password` | POST | Reset with valid token |
| `/api/v1/auth/logout` | POST | Logout with Bearer token |
| `/api/v1/auth/logout-all` | POST | Logout all devices |

### 5.5 Test Event Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/events` | GET | No | List published events |
| `/api/v1/events/search?q=concert` | GET | No | Search by keyword |
| `/api/v1/events/{id}` | GET | No | Get event details |
| `/api/v1/events/{id}/tiers` | GET | No | Get ticket tiers |
| `/api/v1/events/{id}/seats` | GET | No | Get seat map |
| `/api/v1/events` | POST | Admin | Create new event |
| `/api/v1/events/{id}/tiers` | POST | Admin | Add ticket tier |
| `/api/v1/events/{id}/publish` | POST | Admin | Publish event |
| `/api/v1/events/{id}/open-sales` | POST | Admin | Open sales |

### 5.6 Test Booking Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/bookings/reserve` | POST | User | Reserve tickets |
| `/api/v1/bookings` | GET | User | List user reservations |
| `/api/v1/bookings/{id}` | GET | User | Get reservation details |
| `/api/v1/bookings/{id}/cancel` | POST | User | Cancel reservation |

### 5.7 Test Payment Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/payments/initiate` | POST | User | Create Stripe PaymentIntent |
| `/api/v1/payments/reservation/{id}` | GET | User | Get payment status |
| `/api/v1/payments/webhook/stripe` | POST | No | Stripe webhook test |

### 5.8 Test Queue Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/queue/join/{eventId}` | POST | User | Join queue |
| `/api/v1/queue/position/{eventId}` | GET | User | Get position |
| `/api/v1/queue/token/{token}` | GET | User | Validate queue token |

### 5.9 Test Pricing Endpoints via Swagger (NEW)
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/pricing/events/{id}/tiers/{tierId}` | GET | No | Get dynamic price |
| `/api/v1/pricing/lock` | POST | User | Lock price |
| `/api/v1/pricing/locks/{lockId}` | GET | User | Check lock status |
| `/api/v1/pricing/admin/rules` | POST | Admin | Create pricing rule |
| `/api/v1/pricing/admin/rules/{id}` | PUT | Admin | Update pricing rule |
| `/api/v1/pricing/admin/rules/{id}` | DELETE | Admin | Delete pricing rule |
| `/api/v1/pricing/admin/events/{id}/history` | GET | Admin | View price history |

### 5.10 Test MFA Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/mfa/setup` | POST | User | Initialize MFA setup |
| `/api/v1/mfa/setup/confirm` | POST | User | Confirm with TOTP |
| `/api/v1/mfa/disable` | DELETE | User | Disable MFA |
| `/api/v1/mfa/status` | GET | User | Check MFA status |

### 5.11 Test Device Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/devices` | GET | User | List devices |
| `/api/v1/devices/{id}` | DELETE | User | Remove device |
| `/api/v1/devices/others` | DELETE | User | Remove all other |
| `/api/v1/devices/{id}/trust` | POST | User | Trust device |

### 5.12 Test User Endpoints via Swagger
| Endpoint | Method | Auth | Test |
|----------|--------|------|------|
| `/api/v1/users/me` | GET | User | Get current user |
| `/api/v1/users/{id}` | GET | Admin | Get user by ID |

---

## Execution Order

The implementation should follow this sequence:

1. **Phase 1** (Bug Fixes) — Must be done first to ensure stable foundation
2. **Phase 2** (Dynamic Pricing) — Build new feature on stable base
3. **Phase 3** (Swagger Enhancement) — Annotate all controllers including new pricing
4. **Phase 4** (Frontend Testing) — Test with fixed + enhanced backend
5. **Phase 5** (Swagger Testing) — Final verification of all endpoints

---

## File Change Summary

| Category | New Files | Modified Files |
|----------|-----------|---------------|
| Entities | 3 | 0 |
| Enums | 1 | 0 |
| Repositories | 3 | 2 (SeatRepo, ReservationRepo) |
| DTOs - Request | 2 | 0 |
| DTOs - Response | 4 | 0 |
| Services | 3 | 2 (ReservationService, ReservationExpiryService) |
| Controllers | 1 | 5 (Booking, Event, Payment, Queue, User) |
| Config | 0 | 4 (Kafka, Security, CommonApiResponses, application-dev.yml) |
| Infrastructure | 0 | 2 (docker-compose.yml, .gitignore) |
| **Total** | **17** | **15** |
