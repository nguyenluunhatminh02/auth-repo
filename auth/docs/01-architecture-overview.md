# 01 - Architecture Overview

## Tổng quan hệ thống

Enterprise Auth & Booking Platform là một hệ thống đặt vé sự kiện enterprise-grade, được thiết kế để xử lý lượng đồng thời cao (high concurrency), chống oversell, và đảm bảo payment integrity.

## Tech Stack

| Component | Technology | Version |
|-----------|-----------|---------|
| **Framework** | Spring Boot | 3.2.5 |
| **Language** | Java | 17 |
| **Database** | PostgreSQL | 15 |
| **Cache/Session** | Redis | 7 |
| **Message Queue** | Apache Kafka | 3.8.1 (KRaft) |
| **Distributed Lock** | Redisson | 3.27.0 |
| **Payment** | Stripe | 24.18.0 |
| **Auth** | JWT (JJWT 0.12.5) + OAuth2 |
| **MFA** | Google Authenticator (TOTP) |
| **Migration** | Flyway | 10.10.0 |
| **API Docs** | SpringDoc OpenAPI | 2.3.0 |
| **WebSocket** | Spring WebSocket (STOMP) |

## Kiến trúc hệ thống

```
┌─────────────────────────────────────────────────────────────────┐
│                        FRONTEND (React + Vite)                  │
│   Auth Pages │ Event Discovery │ Seat Map │ Checkout │ Queue    │
└──────┬──────────────┬─────────────┬──────────┬─────────┬───────┘
       │              │             │          │         │
       │   REST API   │  WebSocket  │  REST    │ Stripe  │
       ▼              ▼             ▼          ▼         ▼
┌──────────────────────────────────────────────────────────────────┐
│                    SPRING BOOT APPLICATION                        │
│                                                                  │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐        │
│  │   Auth   │  │ Booking  │  │ Payment  │  │  Queue   │        │
│  │Controller│  │Controller│  │Controller│  │Controller│        │
│  └────┬─────┘  └────┬─────┘  └────┬─────┘  └────┬─────┘        │
│       │              │             │              │              │
│  ┌────▼─────┐  ┌────▼─────┐  ┌────▼─────┐  ┌────▼─────┐        │
│  │  Auth    │  │Reservation│  │ Payment  │  │  Queue   │        │
│  │ Service  │  │  Service  │  │ Service  │  │ Service  │        │
│  └────┬─────┘  └────┬─────┘  └────┬─────┘  └────┬─────┘        │
│       │              │             │              │              │
│  ┌────▼─────────────▼──────────────▼──────────────▼──────┐      │
│  │                  REPOSITORY LAYER (JPA)                │      │
│  └────┬─────────────┬──────────────┬──────────────┬──────┘      │
└───────┼─────────────┼──────────────┼──────────────┼──────────────┘
        │             │              │              │
   ┌────▼────┐   ┌───▼────┐   ┌────▼────┐   ┌────▼────┐
   │PostgreSQL│   │ Redis  │   │ Kafka   │   │ Stripe  │
   │  (Data) │   │(Cache/ │   │(Events/ │   │(Payment)│
   │         │   │ Lock)  │   │ Notify) │   │         │
   └─────────┘   └────────┘   └─────────┘   └─────────┘
```

## Package Structure

```
com.enterprise.auth/
├── AuthApplication.java          # Main entry point
├── config/                       # Configuration classes
│   ├── SecurityConfig.java       # Spring Security (JWT, CORS, endpoints)
│   ├── RedisConfig.java          # Redis connection + serialization
│   ├── KafkaConfig.java          # Kafka topics + producer/consumer
│   ├── WebSocketConfig.java      # STOMP WebSocket configuration
│   ├── TicketProperties.java     # Booking/queue/payment settings
│   ├── properties/
│   │   ├── JwtProperties.java    # JWT key + expiration config
│   │   └── SecurityProperties.java # Password, brute force, CORS settings
│   └── swagger/                  # OpenAPI annotation helpers
├── controller/                   # REST API controllers
│   ├── AuthController.java       # Login, register, password, MFA
│   ├── BookingController.java    # Reserve, cancel, list reservations
│   ├── EventController.java      # CRUD events + admin operations
│   ├── PaymentController.java    # Payment initiation + Stripe webhook
│   ├── QueueController.java      # Virtual queue join/position
│   ├── UserController.java       # User profile management
│   ├── DeviceController.java     # Device/session management
│   └── MfaController.java       # MFA setup/disable
├── dto/                          # Data Transfer Objects
│   ├── request/                  # Incoming request DTOs
│   └── response/                 # Outgoing response DTOs
├── entity/                       # JPA entities
│   ├── User.java                 # Core user entity
│   ├── Event.java                # Event with venue, tiers
│   ├── Seat.java                 # Individual seat with status + version
│   ├── TicketTier.java           # Ticket tier with optimistic locking
│   ├── Reservation.java          # Booking reservation
│   ├── ReservationItem.java      # Individual seat in reservation
│   ├── Payment.java              # Stripe payment record
│   ├── QueueEntry.java           # Virtual queue entry
│   └── enums/                    # Status enums
├── exception/                    # Custom exceptions + global handler
├── repository/                   # JPA repositories with custom queries
├── security/                     # Security components
│   ├── JwtTokenProvider.java     # JWT generation/validation (RSA/HMAC)
│   ├── JwtAuthenticationFilter.java # Request filter
│   ├── CustomUserDetailsService.java
│   ├── UserPrincipal.java
│   └── oauth2/                   # OAuth2 (Google, Microsoft)
└── service/                      # Business logic
    ├── AuthenticationService.java
    ├── ReservationService.java   # Critical booking path
    ├── PaymentService.java       # Stripe integration
    ├── QueueService.java         # Virtual queue
    ├── SeatAvailabilityService.java # Real-time seat map
    └── ...
```

## Data Flow: Booking a Ticket

```
User clicks "Book" → [BookingController] → [ReservationService]
  1. Validate event ON_SALE
  2. Check user ticket limit
  3. Acquire Redisson distributed lock (event:tier)
  4. SELECT seats FOR UPDATE (pessimistic DB lock)
  5. UPDATE seat status → RESERVED
  6. Decrement tier quantity (optimistic version check)
  7. Decrement event available tickets (WHERE >= count)
  8. Create Reservation + ReservationItems
  9. WebSocket broadcast → seat map updates
  10. Kafka publish → async notifications
  11. Release Redisson lock
  
User pays → [PaymentController] → [PaymentService]
  1. Validate reservation PENDING + not expired
  2. Create Stripe PaymentIntent
  3. Save Payment record (PROCESSING)
  4. Return client_secret to frontend
  
Stripe webhook → [PaymentController] → [PaymentService]
  1. Verify Stripe signature
  2. Acquire distributed lock (webhook idempotency)
  3. Mark Payment COMPLETED
  4. confirmReservation() → seats become SOLD
  5. Kafka notify → email + WebSocket
```

## Deployment Architecture

```yaml
# docker-compose.yml services:
- auth-service (Spring Boot, port 8081)
- postgres (port 5432)
- redis (port 6379)
- kafka (KRaft mode, port 9092)
- mailhog (testing SMTP, port 1025/8025)
```

## Environment Profiles

| Profile | Use Case | Key Differences |
|---------|----------|-----------------|
| `dev` | Local development | ddl-auto=update, debug logging, MailHog, symmetric JWT |
| `prod` | Production | ddl-auto=validate, WARN logging, RSA JWT, rate limiting |
| `test` | Test suite | H2/TestContainers, test configs |
