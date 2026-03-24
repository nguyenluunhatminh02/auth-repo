# 🎤 Project Review: Taylor Swift-Style Ticket Booking Platform

## Overview

This project is a **full-stack concert ticket booking system** built on top of an enterprise authentication service. It simulates a high-demand ticketing experience similar to buying Taylor Swift Eras Tour tickets — complete with virtual queues, real-time seat maps, distributed locking, countdown timers, and Stripe payment integration.

## Architecture Summary

```mermaid
graph TB
    subgraph Frontend - React + Vite
        A[EventsPage - Browse Events]
        B[EventDetailPage - Select Seats/Tier]
        C[QueuePage - Virtual Queue]
        D[CheckoutPage - Payment]
        E[MyTicketsPage - Confirmed Tickets]
    end

    subgraph Backend - Spring Boot 3.2.5
        F[EventController]
        G[BookingController]
        H[QueueController]
        I[PaymentController]
        J[ReservationService - Distributed Lock]
        K[QueueService - Redis Sorted Set]
        L[PaymentService - Stripe Integration]
        M[SeatAvailabilityService - WebSocket Broadcast]
        N[ReservationExpiryService - Scheduler]
    end

    subgraph Infrastructure
        O[(PostgreSQL 15)]
        P[(Redis 7)]
        Q[Kafka - Event Bus]
        R[MailHog - Email Testing]
        S[Stripe API]
    end

    A --> F
    B --> G
    B --> M
    C --> K
    D --> L
    G --> J
    J --> O
    J --> P
    J --> Q
    K --> P
    L --> S
    M --> P
    N --> J
end
```

## Booking Flow - Like Taylor Swift Ticket Sales

```mermaid
sequenceDiagram
    participant User
    participant Frontend
    participant Queue as QueueService
    participant Booking as ReservationService
    participant Redis
    participant DB as PostgreSQL
    participant WS as WebSocket
    participant Stripe

    User->>Frontend: Browse Events
    Frontend->>Frontend: Show Taylor Swift Eras Tour 2026
    User->>Frontend: Click Buy Tickets

    alt High Demand - Queue Enabled
        User->>Queue: Join Virtual Queue
        Queue->>Redis: Atomic counter for position
        Queue->>Redis: Add to Sorted Set
        Queue-->>User: Position 1,247 - Est. wait 8 min
        loop Every 5 seconds
            Queue->>Queue: Process batch of 100 users
            Queue->>WS: Push position update
        end
        Queue-->>User: Your turn! 15 min to book
    end

    User->>Frontend: Select Tier - VIP Floor $899.99
    User->>Frontend: Select seats A-1-5, A-1-6
    User->>Booking: Reserve Tickets

    Booking->>Redis: Acquire distributed lock
    Booking->>DB: Pessimistic write lock on seats
    Booking->>DB: Update seats to RESERVED
    Booking->>DB: Decrement tier availability - optimistic lock
    Booking->>DB: Create reservation - 10 min expiry
    Booking->>WS: Broadcast seat status changed
    Booking->>Kafka: Publish RESERVATION_CREATED
    Booking-->>User: Reservation created - countdown starts

    User->>Stripe: Pay $1,799.98
    Stripe-->>Booking: Webhook - payment_intent.succeeded
    Booking->>DB: Seats to SOLD, Reservation to CONFIRMED
    Booking->>WS: Broadcast final seat update
    Booking-->>User: Tickets confirmed!
end
```

## What Works Well - Taylor Swift Scale Features

### 1. Virtual Queue System
- **Redis Sorted Set** for O(1) position lookups
- **Atomic counter** for fair position assignment
- **Batch processing** - releases 100 users every 5 seconds
- **15-minute active window** before slot expires
- **WebSocket push** for real-time position updates
- Frontend shows animated queue page with position, estimated wait

### 2. Concurrency Protection
- **Redisson distributed lock** per event+tier combination
- **Pessimistic DB write lock** on specific seat rows
- **Optimistic versioning** on TicketTier quantity - prevents overselling
- **Double validation** - check availability before AND after lock

### 3. Reservation Expiration
- 10-minute countdown timer on pending reservations
- Scheduled cleanup releases expired seats back to AVAILABLE
- Frontend CountdownTimer component with onExpire callback
- Seats and tier quantities restored atomically

### 4. Real-time Updates via WebSocket
- STOMP over SockJS for browser compatibility
- Seat status broadcast to all viewers of an event
- Queue position pushed to individual users
- Booking confirmation notifications

### 5. Seat Map UI
- Interactive visual seat selector with sections A-D
- Color-coded: green=available, blue=selected, amber=reserved, gray=sold
- Stage visualization at top
- Selection summary with running total

### 6. Seed Data
- Taylor Swift Eras Tour 2026 at MSG - 4 tiers from $99.99 to $899.99
- Coldplay, Ed Sheeran, NBA Finals, Hamilton, Dave Chappelle
- 400 generated seats for Taylor Swift - sections A-D, rows 1-5, seats 1-20

## Issues Found and Fix Plan

### Critical Issues

| # | Issue | Where | Impact |
|---|-------|-------|--------|
| 1 | Frontend API base URL points to port 8081 but backend runs on 8080 | `.env.development` | Frontend cannot connect to backend |
| 2 | Stripe API key not configured - payments will fail | `application.yml` | Payment flow completely broken |
| 3 | No `node_modules` installed for frontend | `auth-frontend/` | Frontend won't start |
| 4 | Docker containers may not be running - PostgreSQL, Redis, Kafka needed | `docker-compose.yml` | Backend won't start |

### Minor Issues

| # | Issue | Where | Impact |
|---|-------|-------|--------|
| 5 | Frontend port in CORS config is 3000 but Vite defaults to 5173 | `application.yml` line 164 | CORS errors possible |
| 6 | Password minimum length is 12 chars with special chars requirement | `application.yml` line 115 | Hard to register test users |
| 7 | SeatMapResponse needs to be Serializable for Redis cache | `SeatMapResponse.java` | Redis cache may fail |

## Steps to Run and Test

### Prerequisites
1. Docker Desktop installed and running
2. Java 17+ installed
3. Node.js 18+ installed
4. Maven 3.8+ installed

### Step 1: Start Infrastructure via Docker
```bash
cd auth
docker-compose up -d postgres redis kafka mailhog
```

### Step 2: Fix Frontend API URL
Change `.env.development` from port 8081 to 8080:
```
VITE_API_BASE_URL=http://localhost:8080/api/v1
```

### Step 3: Start Backend
```bash
cd auth
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
Wait for Flyway migrations and seed data to populate.

### Step 4: Install and Start Frontend
```bash
cd auth-frontend
npm install
npm run dev
```

### Step 5: Test the Booking Flow
1. Open browser at http://localhost:5173
2. Register a new account with a strong password
3. Verify email via MailHog at http://localhost:8025
4. Browse Events page - see Taylor Swift Eras Tour
5. Click into event detail - see seat map and tier selector
6. Select VIP Floor tier, pick 2 seats from Section A
7. Click Reserve Tickets - observe 10-min countdown
8. At checkout, click Pay - will create Stripe PaymentIntent
9. Check My Tickets page for confirmed bookings

### Step 6: Test Queue Flow
1. Open Taylor Swift event - note Queue Enabled badge
2. Click Join Queue
3. Observe position number and animated waiting indicator
4. After batch processing activates your slot - redirected to select tickets

## Verdict: Does it feel like buying Taylor Swift tickets?

**YES, conceptually it nails the experience:**

- Virtual queue with position tracking and estimated wait time
- High-demand event with limited seats and per-user ticket limits - max 4 per person
- Countdown timer pressure - complete within 10 minutes or lose seats
- Real-time seat availability - see seats disappear as others book
- Multiple ticket tiers from VIP Floor $899.99 to GA $99.99
- Animated queue page with bouncing dots and progress indicators
- Sold Out badge when tickets run out

**What would make it even more Taylor Swift-like:**
- Verified Fan presale registration with lottery
- Dynamic pricing - schema exists in V12 migration but not yet implemented
- CAPTCHA/bot protection at queue entry - config exists but not enforced
- Waiting room animation with event artwork and music preview
- Transfer/resale restrictions on confirmed tickets
- Multiple show dates selection
