# Project Review & Frontend Development Plan

## 1. Project Overview

This is a **Taylor Swift-style ticket booking platform** built as a monolithic Spring Boot backend with a React/TypeScript frontend. It combines enterprise-grade authentication with a high-concurrency ticket booking system.

### Tech Stack

| Layer | Technology |
|-------|-----------|
| **Backend** | Spring Boot 3.2.5, Java 17 |
| **Database** | PostgreSQL 15 + Flyway migrations |
| **Cache/Sessions** | Redis 7 + Redisson (distributed locks) |
| **Messaging** | Apache Kafka (KRaft mode) |
| **Real-time** | STOMP over SockJS WebSocket |
| **Payments** | Stripe PaymentIntents |
| **Frontend** | React 19, Vite 7, TypeScript, TailwindCSS 4 |
| **State** | Zustand + React Query |
| **Email** | MailHog (dev) / SMTP (prod) |

---

## 2. Backend API Inventory

### 2.1 Auth Controller — `/api/v1/auth`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/login` | ❌ | Login with email/password → JWT or MFA challenge |
| POST | `/register` | ❌ | Register new user → verification email |
| POST | `/verify-mfa` | ❌ | Complete MFA login with TOTP code |
| POST | `/refresh-token` | ❌ | Rotate access/refresh tokens |
| POST | `/logout` | ✅ | Logout current device |
| POST | `/logout-all` | ✅ | Logout from all devices |
| GET | `/verify-email?token=` | ❌ | Verify email address |
| POST | `/forgot-password` | ❌ | Request password reset email |
| POST | `/reset-password` | ❌ | Reset password with token |
| POST | `/change-password` | ✅ | Change password for authenticated user |

### 2.2 User Controller — `/api/v1/users`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/me` | ✅ | Get current user profile |
| GET | `/{id}` | ✅ ADMIN | Get user by ID |

### 2.3 MFA Controller — `/api/v1/mfa`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/setup` | ✅ | Initialize MFA setup → QR code + backup codes |
| POST | `/setup/confirm` | ✅ | Confirm MFA setup with TOTP code |
| DELETE | `/disable` | ✅ | Disable MFA |
| GET | `/status` | ✅ | Get MFA status |

### 2.4 Device Controller — `/api/v1/devices`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/` | ✅ | List all user devices |
| DELETE | `/{deviceId}` | ✅ | Remove a specific device |
| DELETE | `/others` | ✅ | Remove all devices except current |
| POST | `/{deviceId}/trust` | ✅ | Mark device as trusted |

### 2.5 Event Controller — `/api/v1/events`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/` | ❌ | List events (paginated) |
| GET | `/search?q=` | ❌ | Search events by name/artist |
| GET | `/{eventId}` | ❌ | Get event details with tiers |
| GET | `/{eventId}/tiers` | ❌ | Get ticket tiers |
| GET | `/{eventId}/seats` | ❌ | Get real-time seat map |
| POST | `/` | ✅ ADMIN | Create event |
| POST | `/{eventId}/tiers` | ✅ ADMIN | Add ticket tier |
| POST | `/{eventId}/publish` | ✅ ADMIN | Publish event |
| POST | `/{eventId}/open-sales` | ✅ ADMIN | Open ticket sales |

### 2.6 Booking Controller — `/api/v1/bookings`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/reserve` | ✅ | Reserve tickets (distributed lock) |
| GET | `/` | ✅ | Get my reservations |
| GET | `/{reservationId}` | ✅ | Get reservation details |
| POST | `/{reservationId}/cancel` | ✅ | Cancel reservation |

### 2.7 Queue Controller — `/api/v1/queue`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/join/{eventId}` | ✅ | Join virtual queue |
| GET | `/position/{eventId}` | ✅ | Check queue position |
| GET | `/token/{queueToken}` | ❌ | Validate queue token |

### 2.8 Payment Controller — `/api/v1/payments`

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/initiate` | ✅ | Create Stripe PaymentIntent |
| GET | `/reservation/{reservationId}` | ✅ | Get payment status |
| POST | `/webhook/stripe` | ❌ | Stripe webhook handler |

### 2.9 WebSocket Channels

| Channel | Type | Description |
|---------|------|-------------|
| `/topic/events/{eventId}/seats` | Broadcast | Real-time seat availability |
| `/topic/events/{eventId}/queue` | Broadcast | Queue stats |
| `/user/{userId}/queue/position` | Personal | Queue position updates |
| `/user/{userId}/queue/booking-status` | Personal | Booking confirmation/expiry |

---

## 3. Existing Frontend Analysis

### 3.1 Pages Already Implemented

| Page | File | Status | Notes |
|------|------|--------|-------|
| Login | `LoginPage.tsx` | ✅ Complete | Email/password + OAuth2 Google/Microsoft |
| Register | `RegisterPage.tsx` | ✅ Exists | Needs verification |
| MFA Verify | `MfaVerifyPage.tsx` | ✅ Exists | TOTP code entry |
| Forgot Password | `ForgotPasswordPage.tsx` | ✅ Exists | Email input |
| Reset Password | `ResetPasswordPage.tsx` | ✅ Exists | New password form |
| Email Verify | `EmailVerifyPage.tsx` | ✅ Exists | Token verification |
| OAuth2 Redirect | `OAuth2RedirectPage.tsx` | ✅ Exists | Token capture |
| Dashboard | `DashboardPage.tsx` | ✅ Complete | Account overview + devices |
| Profile | `ProfilePage.tsx` | ✅ Exists | Needs verification |
| Security | `SecurityPage.tsx` | ✅ Exists | MFA + password change |
| Devices | `DevicesPage.tsx` | ✅ Exists | Device management |
| Events List | `EventsPage.tsx` | ✅ Complete | Search + grid + pagination |
| Event Detail | `EventDetailPage.tsx` | ✅ Complete | Seat map + tier selector + booking |
| Queue | `QueuePage.tsx` | ✅ Complete | Position + animation + WebSocket |
| Checkout | `CheckoutPage.tsx` | ✅ Complete | Order summary + countdown + payment |
| My Tickets | `MyTicketsPage.tsx` | ✅ Complete | Reservation list by status |

### 3.2 Components Already Built

| Component | File | Description |
|-----------|------|-------------|
| SeatMap | `tickets/SeatMap.tsx` | Interactive seat grid with status colors |
| TierSelector | `tickets/TierSelector.tsx` | Ticket tier picker with quantity |
| CountdownTimer | `tickets/CountdownTimer.tsx` | Reservation/sale countdown |
| AppLayout | `layouts/AppLayout.tsx` | Nav header + mobile bottom bar |
| AuthLayout | `layouts/AuthLayout.tsx` | Centered auth forms |
| ProtectedRoute | `guards/ProtectedRoute.tsx` | Auth guard |
| GuestRoute | `guards/GuestRoute.tsx` | Guest-only guard |
| UI Components | `ui/` | Button, Card, Input, Label, Badge, Separator |

### 3.3 API Clients Already Built

| Module | File | Coverage |
|--------|------|----------|
| Auth API | `auth.api.ts` | Login, register, MFA verify, refresh, logout, forgot/reset password |
| User API | `user.api.ts` | Get current user |
| Device API | `device.api.ts` | List, remove, trust devices |
| MFA API | `mfa.api.ts` | Setup, confirm, disable, status |
| Ticket API | `ticket.api.ts` | Events, bookings, payments, queue |

### 3.4 State Management

| Store | File | Purpose |
|-------|------|---------|
| Auth Store | `authStore.ts` | User, tokens, MFA state (persisted) |
| Ticket Store | `ticketStore.ts` | Events, seat map, reservations, queue, countdown |

---

## 4. Current Issues & Gaps

### 4.1 Configuration Issues
- **Port mismatch**: Backend runs on `8081` (application.yml `server.port: 8081`), frontend `.env.development` points to `http://localhost:8081/api/v1` — ✅ correctly aligned
- **WebSocket URL**: Hook defaults to `http://localhost:8080/ws/tickets` but backend runs on `8081` — needs `VITE_WS_URL` in `.env.development`

### 4.2 Frontend Gaps — Taylor Swift Booking Experience
The current frontend has all the core booking pages, but to truly feel like booking Taylor Swift tickets, it needs:

1. **No admin panel** — Cannot create events, add tiers, publish, or open sales from the UI
2. **No "Eras Tour" branding/theming** — Generic purple theme, no concert-specific visuals
3. **Missing `.env.development` WebSocket URL** — WebSocket wont connect properly
4. **Toaster provider not visible** — Need to verify `react-hot-toast` Toaster is mounted in main.tsx
5. **No loading/skeleton states on some pages** — Profile, Security pages may need polish
6. **No Stripe Elements integration** — Checkout shows a placeholder message instead of real payment form

---

## 5. Execution Plan

### Phase 1: Infrastructure & Backend Verification

```
1. Start Docker services: docker-compose up -d (in auth/ directory)
2. Wait for all services to be healthy
3. Build & run Spring Boot backend: mvn spring-boot:run -Dspring-boot.run.profiles=dev
4. Verify Swagger UI at http://localhost:8081/swagger-ui.html
5. Test key APIs with curl/Swagger
```

### Phase 2: Frontend Setup & Testing

```
1. cd auth-frontend && npm install
2. Fix .env.development to add VITE_WS_URL=http://localhost:8081/ws/tickets
3. npm run dev → verify at http://localhost:5173
4. Test registration flow → check MailHog at http://localhost:8025
5. Test login flow → verify JWT token storage
6. Test event browsing → verify API calls
7. Test seat selection → verify WebSocket connection
8. Test booking/checkout flow
9. Test queue system
```

### Phase 3: Frontend Enhancement — Taylor Swift Experience

```
1. Fix WebSocket URL configuration
2. Verify all pages render correctly with real data
3. Fix any TypeScript/runtime errors
4. Polish UI with concert-themed styling
5. Ensure mobile responsiveness
6. Add admin panel for event management (if desired)
```

---

## 6. Architecture Diagram

```mermaid
graph TB
    subgraph Frontend
        A[React App :5173] --> B[API Client - Axios]
        A --> C[WebSocket - STOMP/SockJS]
        A --> D[Zustand Stores]
        A --> E[React Query Cache]
    end

    subgraph Backend
        F[Spring Boot :8081] --> G[Security Filter Chain]
        G --> H[JWT Authentication]
        G --> I[OAuth2 Handler]
        F --> J[REST Controllers]
        J --> K[Services Layer]
        K --> L[JPA Repositories]
        K --> M[Redis Cache]
        K --> N[Kafka Producer]
        F --> O[WebSocket STOMP Broker]
    end

    subgraph Infrastructure
        P[(PostgreSQL :5432)]
        Q[(Redis :6379)]
        R[Kafka :9092]
        S[MailHog :1025/:8025]
    end

    B --> F
    C --> O
    L --> P
    M --> Q
    N --> R
    K --> S
```

## 7. Booking Flow — Like Taylor Swift Eras Tour

```mermaid
sequenceDiagram
    participant U as User
    participant FE as Frontend
    participant BE as Backend
    participant WS as WebSocket
    participant Redis as Redis
    participant Stripe as Stripe

    U->>FE: Browse Events
    FE->>BE: GET /events
    BE-->>FE: Event list

    U->>FE: Click Event
    FE->>BE: GET /events/{id}
    FE->>BE: GET /events/{id}/seats
    BE-->>FE: Event + Seat Map

    FE->>WS: Subscribe /topic/events/{id}/seats
    Note over FE,WS: Real-time seat updates

    alt Queue Required
        U->>FE: Join Queue
        FE->>BE: POST /queue/join/{eventId}
        BE->>Redis: Add to sorted set
        BE-->>FE: Queue position
        WS-->>FE: Position updates
        Note over U,FE: Wait for ACTIVE status
    end

    U->>FE: Select Tier + Seats
    U->>FE: Reserve Tickets
    FE->>BE: POST /bookings/reserve
    BE->>Redis: Distributed lock
    BE-->>FE: Reservation with 10min expiry

    Note over FE: Countdown timer starts

    U->>FE: Pay
    FE->>BE: POST /payments/initiate
    BE->>Stripe: Create PaymentIntent
    BE-->>FE: clientSecret
    FE->>Stripe: Confirm payment

    Stripe->>BE: Webhook: payment_intent.succeeded
    BE->>BE: Confirm reservation
    WS-->>FE: Booking CONFIRMED
```

---

## 8. Summary

The project is **very well-built** — both backend and frontend are comprehensive. The backend has a complete booking system similar to Ticketmaster/the Eras Tour:

- ✅ Virtual queue for high-demand events
- ✅ Real-time seat availability via WebSocket
- ✅ Distributed locking for concurrent seat reservations
- ✅ 10-minute reservation expiry with countdown
- ✅ Stripe payment integration
- ✅ Bot protection
- ✅ Enterprise auth (JWT, MFA, OAuth2, device management)

The frontend already covers all the major flows. The main remaining work is:
1. **Testing** — Start infrastructure, run both services, verify everything works end-to-end
2. **Bug fixes** — Fix WebSocket URL, verify all API integrations
3. **Polish** — Make it feel more like a Taylor Swift concert booking experience with theming and UX refinements
