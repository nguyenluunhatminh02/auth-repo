# 08 - Configuration Reference

## Tổng quan

Hệ thống sử dụng Spring Boot profiles:
- **default** (`application.yml`) — Base config, dùng cho development
- **dev** (`application-dev.yml`) — Development overrides
- **prod** (`application-prod.yml`) — Production overrides
- **test** (`application-test.yml`) — Test overrides

## 1. Database Configuration

### Default (application.yml)

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/auth_booking_db
    username: postgres
    password: postgres
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
      leak-detection-threshold: 60000   # Detect connection leaks

  jpa:
    hibernate:
      ddl-auto: validate    # NEVER use 'update' in production
    open-in-view: false     # Prevent lazy loading in views
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        default_schema: public
        jdbc:
          batch_size: 20
        order_inserts: true
        order_updates: true
        generate_statistics: false

  flyway:
    enabled: true
    locations: classpath:db/migration
```

### Dev overrides

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: update      # OK for dev only
    show-sql: true
```

### Prod overrides

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
```

---

## 2. Redis Configuration

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
      password: ""          # Set via env var in prod
      timeout: 5000
      lettuce:
        pool:
          max-active: 16
          max-idle: 8
          min-idle: 4
```

### Redis Data Keys

| Key Pattern | Type | TTL | Purpose |
|------------|------|-----|---------|
| `auth:blacklist:{tokenId}` | String | token expiry | Blacklisted JWT tokens |
| `auth:mfa:{mfaToken}` | Hash | 5 min | Pending MFA verification |
| `lock:booking:{eventId}` | Lock | 30s | Distributed booking lock (Redisson) |
| `lock:payment:webhook:{intentId}` | Lock | 30s | Payment webhook idempotency |
| `queue:event:{eventId}` | Sorted Set | — | Queue positions |
| `queue:counter:{eventId}` | String | 24h | Position counter |
| `seat:map:{eventId}` | Hash | — | Cached seat map |

---

## 3. Kafka Configuration

```yaml
spring:
  kafka:
    bootstrap-servers: localhost:9092
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
      properties:
        enable.idempotence: true   # Exactly-once semantics
        retries: 3
    consumer:
      group-id: booking-group
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: "com.enterprise.auth.dto,com.enterprise.auth.event"
        enable-auto-commit: false
    listener:
      ack-mode: manual              # Manual offset commit
```

### Kafka Topics

| Topic | Producer | Consumer | Content |
|-------|----------|----------|---------|
| `reservation-events` | BookingNotificationService | — | Reservation created/confirmed/cancelled |
| `notification-events` | BookingNotificationService | — | Email notification triggers |
| `payment-events` | PaymentService | — | Payment completed/failed |

---

## 4. JWT Configuration

### Properties Class: `JwtProperties`

```yaml
jwt:
  secret: "your-256-bit-secret"       # HMAC-HS512 (dev only)
  access-token-expiration: 900000     # 15 minutes (ms)
  refresh-token-expiration: 604800000 # 7 days (ms)
  mfa-token-expiration: 300000        # 5 minutes (ms)
  issuer: "enterprise-auth"
  
  # RSA keys (production)
  rsa:
    public-key: classpath:keys/public.pem
    private-key: classpath:keys/private.pem
```

### Algorithm Selection

| Profile | Algorithm | Key Size |
|---------|-----------|----------|
| dev | HMAC-HS512 | 256-bit secret |
| prod | RSA-256 | 2048-bit RSA keypair |

---

## 5. Security Configuration

### Properties Class: `SecurityProperties`

```yaml
security:
  cors:
    allowed-origins:
      - "http://localhost:5173"       # Vite dev server
      - "http://localhost:3000"
    allowed-methods:
      - GET
      - POST
      - PUT
      - DELETE
      - PATCH
    allowed-headers:
      - "*"
    allow-credentials: true
    max-age: 3600

  brute-force:
    max-attempts: 5
    lock-duration-minutes: 30
    track-ip: true
    max-ip-attempts: 20

  password:
    min-length: 8
    max-length: 100
    require-uppercase: true
    require-lowercase: true
    require-digit: true
    require-special: true
    history-count: 5                  # Prevent reuse of last 5 passwords

  device:
    max-per-user: 3
    require-verification-for-new: false
```

---

## 6. Ticket/Booking Configuration

### Properties Class: `TicketProperties`

```yaml
ticket:
  reservation:
    expiry-minutes: 15               # Time to complete payment
    max-tickets-per-user: 4
    max-seats-per-request: 10

  queue:
    batch-size: 100                  # Users activated per batch
    process-interval-ms: 5000        # Scheduler interval
    active-slot-duration-seconds: 900 # 15 min to book after activation
    activation-threshold: 50          # Min queue size to enable

  seat:
    cache-ttl-minutes: 5
    websocket-update-enabled: true
```

---

## 7. Stripe Configuration

```yaml
stripe:
  secret-key: ${STRIPE_SECRET_KEY}
  publishable-key: ${STRIPE_PUBLISHABLE_KEY}
  webhook-secret: ${STRIPE_WEBHOOK_SECRET}
  currency: usd
```

> **CRITICAL**: Never commit real Stripe keys. Use environment variables.

---

## 8. Email Configuration

```yaml
spring:
  mail:
    host: smtp.gmail.com
    port: 587
    username: ${MAIL_USERNAME}
    password: ${MAIL_PASSWORD}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true

app:
  email:
    from: "noreply@yourdomain.com"
    verification-url: "http://localhost:5173/verify-email"
    reset-password-url: "http://localhost:5173/reset-password"
```

---

## 9. OAuth2 Configuration

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
            scope:
              - email
              - profile
            redirect-uri: "{baseUrl}/api/v1/auth/oauth2/callback/{registrationId}"
          microsoft:
            client-id: ${MS_CLIENT_ID}
            client-secret: ${MS_CLIENT_SECRET}
            scope:
              - openid
              - email
              - profile
```

---

## 10. Logging Configuration

### Default (Production-safe)

```yaml
logging:
  level:
    root: INFO
    com.enterprise.auth: INFO
    org.springframework.security: WARN
    org.hibernate.SQL: WARN
    org.hibernate.type.descriptor.sql: WARN
```

### Dev overrides

```yaml
logging:
  level:
    com.enterprise.auth: DEBUG
    org.springframework.security: DEBUG
    org.hibernate.SQL: DEBUG
```

---

## 11. WebSocket Configuration

```yaml
# Configured in WebSocketConfig.java
websocket:
  endpoint: /ws
  stomp-broker:
    - /topic
    - /queue
  app-prefix: /app
  allowed-origins:
    - "http://localhost:5173"
```

---

## 12. Environment Variables (Production)

```bash
# Database
DATABASE_URL=jdbc:postgresql://db-host:5432/prod_db
DATABASE_USERNAME=prod_user
DATABASE_PASSWORD=<strong-password>

# Redis
REDIS_HOST=redis-host
REDIS_PORT=6379
REDIS_PASSWORD=<redis-password>

# Kafka
KAFKA_BOOTSTRAP_SERVERS=kafka-host:9092

# JWT (RSA keys in prod)
JWT_RSA_PUBLIC_KEY=classpath:keys/public.pem
JWT_RSA_PRIVATE_KEY=classpath:keys/private.pem

# Stripe
STRIPE_SECRET_KEY=sk_live_xxx
STRIPE_PUBLISHABLE_KEY=pk_live_xxx
STRIPE_WEBHOOK_SECRET=whsec_xxx

# OAuth2
GOOGLE_CLIENT_ID=xxx.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=xxx
MS_CLIENT_ID=xxx
MS_CLIENT_SECRET=xxx

# Email
MAIL_USERNAME=noreply@yourdomain.com
MAIL_PASSWORD=<app-password>

# Spring
SPRING_PROFILES_ACTIVE=prod
```

---

## 13. Docker Compose Services

```yaml
services:
  postgres:
    image: postgres:15-alpine
    ports: ["5432:5432"]
    environment:
      POSTGRES_DB: auth_booking_db
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    ports: ["6379:6379"]
    command: redis-server --appendonly yes

  kafka:
    image: apache/kafka:3.8.1
    ports: ["9092:9092"]
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_LISTENERS: PLAINTEXT://:9092,CONTROLLER://:9093
      # KRaft mode (no Zookeeper)

  app:
    build: .
    ports: ["8080:8080"]
    depends_on: [postgres, redis, kafka]
    environment:
      SPRING_PROFILES_ACTIVE: prod
      # ... all env vars above
```

---

## 14. Production Checklist

| Item | Status | Notes |
|------|--------|-------|
| `ddl-auto: validate` | ✅ | Never `update` in prod |
| SQL logging OFF | ✅ | `WARN` level |
| RSA JWT keys | ⚠️ | Generate and configure |
| Stripe live keys | ⚠️ | Set via env vars |
| CORS restrict origins | ⚠️ | Remove localhost |
| Email SMTP configured | ⚠️ | Real SMTP provider |
| HikariCP leak detection | ✅ | 60s threshold |
| Kafka idempotent producer | ✅ | Configured |
| Redis password | ⚠️ | Set in production |
| HTTPS only | ⚠️ | Configure reverse proxy |
| Rate limiting | ⚠️ | Configure at API gateway |
