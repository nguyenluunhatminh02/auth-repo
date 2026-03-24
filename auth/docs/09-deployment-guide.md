# 09 - Deployment Guide

## 1. Prerequisites

| Software | Version | Purpose |
|----------|---------|---------|
| Java | 17+ | Runtime |
| Maven | 3.8+ | Build tool |
| PostgreSQL | 15+ | Primary database |
| Redis | 7+ | Cache, locks, queues |
| Apache Kafka | 3.8+ | Async messaging |
| Docker | 24+ | Containerization |
| Docker Compose | 2.0+ | Multi-container orchestration |

## 2. Quick Start (Development)

### 2.1 Start Infrastructure

```bash
cd auth/
docker-compose up -d postgres redis kafka
```

### 2.2 Build & Run

```bash
# Build
mvn clean package -DskipTests

# Run with dev profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# OR run JAR directly
java -jar target/auth-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

### 2.3 Verify

```bash
# Health check
curl http://localhost:8080/actuator/health

# Test login
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Test","lastName":"User","email":"test@test.com","password":"Test@1234","confirmPassword":"Test@1234"}'
```

## 3. Docker Deployment

### 3.1 Dockerfile

```dockerfile
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/auth-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 3.2 Build Docker Image

```bash
# Build application
mvn clean package -DskipTests

# Build Docker image
docker build -t booking-auth:latest .
```

### 3.3 Full Stack with Docker Compose

```bash
# Start everything
docker-compose up -d

# Check logs
docker-compose logs -f app

# Stop
docker-compose down
```

## 4. Production Deployment

### 4.1 JVM Tuning

```bash
java \
  -Xms512m \
  -Xmx2g \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=/var/log/app/ \
  -Djava.security.egd=file:/dev/./urandom \
  -jar app.jar \
  --spring.profiles.active=prod
```

### 4.2 Environment Variables

Xem chi tiết tại [08-configuration-reference.md](08-configuration-reference.md#12-environment-variables-production).

Tối thiểu cần set:

```bash
# Required
SPRING_PROFILES_ACTIVE=prod
DATABASE_URL=jdbc:postgresql://db:5432/prod_db
DATABASE_USERNAME=app_user
DATABASE_PASSWORD=<strong>
REDIS_HOST=redis
REDIS_PASSWORD=<strong>
KAFKA_BOOTSTRAP_SERVERS=kafka:9092
STRIPE_SECRET_KEY=sk_live_xxx
STRIPE_WEBHOOK_SECRET=whsec_xxx
JWT_RSA_PRIVATE_KEY=file:/keys/private.pem
JWT_RSA_PUBLIC_KEY=file:/keys/public.pem
```

### 4.3 Generate RSA Keys

```bash
# Generate RSA keypair
openssl genrsa -out private.pem 2048
openssl rsa -in private.pem -pubout -out public.pem

# Mount in Docker
docker run -v ./keys:/keys booking-auth:latest
```

### 4.4 Database Setup

```bash
# Create database
psql -U postgres -c "CREATE DATABASE prod_db;"
psql -U postgres -c "CREATE USER app_user WITH PASSWORD 'strong_password';"
psql -U postgres -c "GRANT ALL ON DATABASE prod_db TO app_user;"

# Flyway will auto-migrate on startup (validate in prod)
# First deployment: set ddl-auto=none, let Flyway create schema
```

## 5. Scaling Architecture

### 5.1 Horizontal Scaling

```
                    ┌──────────────┐
                    │  NGINX / ALB │
                    │ (Load Balancer)
                    └──────┬───────┘
                           │
              ┌────────────┼────────────┐
              │            │            │
         ┌────▼───┐   ┌───▼────┐  ┌───▼────┐
         │ App-1  │   │ App-2  │  │ App-3  │
         │ :8080  │   │ :8080  │  │ :8080  │
         └────┬───┘   └───┬────┘  └───┬────┘
              │            │            │
    ┌─────────┼────────────┼────────────┼─────────┐
    │         │            │            │         │
┌───▼──┐  ┌──▼───┐   ┌────▼────┐  ┌───▼─────┐   │
│Postgres│ │Redis │   │  Kafka  │  │ Stripe  │   │
│(Primary)│ │Cluster│  │ Cluster │  │   API   │   │
└────────┘ └──────┘   └─────────┘  └─────────┘   │
    │                                              │
┌───▼──────┐                                      │
│ Postgres │                                      │
│ (Replica)│──────────────────────────────────────┘
└──────────┘
```

### 5.2 Stateless Design

Tất cả instances đều stateless:
- **JWT tokens**: No server-side session
- **Redis**: Shared token blacklist, distributed locks
- **Kafka**: Shared message bus
- **PostgreSQL**: Single source of truth

→ Có thể scale horizontally bất kỳ lúc nào.

### 5.3 Connection Pool Sizing

```
Per instance:
  HikariCP: max-pool-size = 20
  Redis: max-active = 16

For 3 instances:
  PostgreSQL max_connections >= 60 + 10 (admin)
  Redis: max-clients >= 48 + buffer
```

## 6. Monitoring

### 6.1 Spring Actuator Endpoints

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: authorized
```

### 6.2 Key Metrics to Monitor

| Metric | Alert Threshold | Description |
|--------|----------------|-------------|
| `hikaricp.connections.active` | > 80% pool | DB connection usage |
| `http.server.requests` (p99) | > 2s | API latency |
| `jvm.memory.used` | > 80% max | Memory pressure |
| `reservation.created` | sudden drop | Booking system health |
| `payment.failed` | > 5% of total | Payment issues |
| `queue.size` per event | > 100K | Queue capacity |

### 6.3 Health Checks

```bash
# Application health
GET /actuator/health
# Returns: UP/DOWN for db, redis, kafka, diskSpace

# Readiness probe (K8s)
GET /actuator/health/readiness

# Liveness probe (K8s)
GET /actuator/health/liveness
```

## 7. Backup Strategy

### 7.1 PostgreSQL

```bash
# Daily full backup
pg_dump -U app_user -Fc prod_db > backup_$(date +%Y%m%d).dump

# Point-in-time recovery: enable WAL archiving
wal_level = replica
archive_mode = on
archive_command = 'cp %p /backups/wal/%f'
```

### 7.2 Redis

```bash
# RDB snapshot (default)
save 900 1        # Save if 1 key changed in 15 min
save 300 10       # Save if 10 keys changed in 5 min

# AOF (recommended for durability)
appendonly yes
appendfsync everysec
```

## 8. Security Hardening

| Action | Implementation |
|--------|---------------|
| HTTPS only | Terminate SSL at load balancer (nginx/ALB) |
| CORS restrictions | Remove localhost origins in prod |
| Stripe webhook validation | Verify `Stripe-Signature` header |
| Rate limiting | Configure at API gateway (nginx/Kong) |
| SQL injection protection | Already handled by JPA parameterized queries |
| XSS prevention | Response Content-Type headers, no HTML rendering |
| CSRF | Disabled (stateless JWT, no cookies) |
| Secrets management | Use vault (HashiCorp Vault / AWS Secrets Manager) |
| Database encryption | Enable PostgreSQL TLS |
| Redis encryption | Enable Redis TLS in production |

## 9. Troubleshooting

### Common Issues

| Problem | Cause | Solution |
|---------|-------|----------|
| `Connection pool exhausted` | Long queries, leak | Check `leak-detection-threshold`, optimize queries |
| `OptimisticLockException` | Concurrent booking | Expected behavior — client should retry |
| `INSUFFICIENT_TICKETS` | Sold out | Normal — all layers prevented oversell |
| `Stripe webhook 400` | Wrong webhook secret | Verify `STRIPE_WEBHOOK_SECRET` env var |
| `Redis connection refused` | Redis down | Check Redis health, restart if needed |
| `Kafka producer timeout` | Kafka unreachable | Check Kafka broker status |
| `Flyway migration failed` | Schema drift | Run `flyway repair` then `flyway migrate` |
| `JWT signature invalid` | Wrong key in multi-instance | Ensure all instances share same RSA keys |

### Logs to Check

```bash
# Application logs
docker-compose logs -f app | grep ERROR

# PostgreSQL slow queries
docker exec postgres psql -U postgres -c "SELECT * FROM pg_stat_activity WHERE state = 'active';"

# Redis monitor
docker exec redis redis-cli MONITOR

# Kafka consumer lag
docker exec kafka kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group booking-group
```
