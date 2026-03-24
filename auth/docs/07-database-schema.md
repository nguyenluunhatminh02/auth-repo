# 07 - Database Schema & Migrations

## Tổng quan

- **Database**: PostgreSQL 15
- **Migration tool**: Flyway
- **Total tables**: 22 (20 entities + 2 join tables) + 3 dynamic pricing tables
- **Total migrations**: V1 → V12
- **ORM**: Hibernate 6+ (Spring Boot 3.2.5)

## 1. Entity Relationship Diagram

```
┌──────────────────────────────────────────────────────────────────────┐
│                         AUTH DOMAIN                                  │
│                                                                      │
│  ┌─────────┐ M:N ┌───────┐ M:N ┌────────────┐                      │
│  │  users   │────→│ roles │────→│permissions │                      │
│  └────┬─────┘     └───────┘     └────────────┘                      │
│       │                                                              │
│  ┌────┼──────────┬─────────────┬──────────────┬───────────────┐     │
│  │    │          │             │              │               │     │
│  │  1:N        1:1           1:N            1:N             1:N    │
│  │    │          │             │              │               │     │
│  │  ┌─▼───────┐ ┌▼──────────┐ ┌▼───────────┐ ┌▼────────────┐│     │
│  │  │ devices │ │mfa_secrets│ │oauth_accts │ │password_hist││     │
│  │  └─────────┘ └───────────┘ └────────────┘ └─────────────┘│     │
│  │                                                           │     │
│  │  ┌──────────────┐  ┌───────────────┐  ┌──────────┐      │     │
│  │  │verif_tokens  │  │login_attempts │  │audit_logs│      │     │
│  │  └──────────────┘  └───────────────┘  └──────────┘      │     │
│  └───────────────────────────────────────────────────────────┘     │
│                                                                      │
├──────────────────────────────────────────────────────────────────────┤
│                       BOOKING DOMAIN                                 │
│                                                                      │
│  ┌────────┐ 1:N ┌────────┐ 1:N ┌──────────────┐                    │
│  │ venues │────→│ events │────→│ ticket_tiers │                    │
│  └────────┘     └───┬────┘     └──────┬───────┘                    │
│                     │                  │                             │
│                    1:N                1:N                            │
│                     │                  │                             │
│                ┌────▼───┐         ┌────▼────┐                       │
│                │ seats  │         │  (FK)   │                       │
│                └────┬───┘         └─────────┘                       │
│                     │                                                │
│  users ──1:N──┌─────▼──────────┐ 1:N ┌──────────────────┐          │
│               │ reservations   │────→│reservation_items │          │
│               └───────┬────────┘     └──────────────────┘          │
│                       │                                              │
│                      1:N                                             │
│                       │                                              │
│                 ┌─────▼─────┐    ┌──────────────┐                   │
│                 │ payments  │    │queue_entries │                   │
│                 └───────────┘    └──────────────┘                   │
└──────────────────────────────────────────────────────────────────────┘
```

## 2. Tables — Auth Domain

### 2.1 `users`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| email | VARCHAR(255) | NOT NULL, UNIQUE |
| password_hash | VARCHAR(255) | NULLABLE (OAuth users) |
| first_name | VARCHAR(100) | NULLABLE |
| last_name | VARCHAR(100) | NULLABLE |
| phone_number | VARCHAR(20) | NULLABLE |
| profile_picture | VARCHAR(500) | NULLABLE |
| enabled | BOOLEAN | NOT NULL, default true |
| email_verified | BOOLEAN | NOT NULL, default false |
| account_locked | BOOLEAN | NOT NULL, default false |
| mfa_enabled | BOOLEAN | NOT NULL, default false |
| max_devices | INT | NOT NULL, default 3 |
| email_verified_at | TIMESTAMPTZ | NULLABLE |
| locked_until | TIMESTAMPTZ | NULLABLE |
| password_changed_at | TIMESTAMPTZ | NULLABLE |
| last_login_at | TIMESTAMPTZ | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_users_email(email)`

### 2.2 `roles`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| name | VARCHAR(50) | NOT NULL, UNIQUE |
| description | VARCHAR(255) | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |

**Seed data**: `ROLE_USER`, `ROLE_ADMIN`, `ROLE_MODERATOR`, `USER`, `ADMIN`

### 2.3 `permissions`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| name | VARCHAR(100) | NOT NULL, UNIQUE |
| resource | VARCHAR(100) | NOT NULL |
| action | VARCHAR(50) | NOT NULL |
| description | VARCHAR(255) | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |

**Unique constraint**: `(resource, action)`

**Seed data**: 16 permissions — `USER_READ`, `USER_CREATE`, `USER_UPDATE`, `USER_DELETE`, `ROLE_READ`, `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE`, `AUDIT_READ`, `IP_WHITELIST_READ`, `IP_WHITELIST_CREATE`, `IP_WHITELIST_UPDATE`, `IP_WHITELIST_DELETE`, etc.

### 2.4 `user_roles` (Join table)

| Column | Type | Constraints |
|--------|------|-------------|
| user_id | UUID | FK → users, PK |
| role_id | UUID | FK → roles, PK |

### 2.5 `role_permissions` (Join table)

| Column | Type | Constraints |
|--------|------|-------------|
| role_id | UUID | FK → roles, PK |
| permission_id | UUID | FK → permissions, PK |

### 2.6 `user_devices`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| device_id | VARCHAR(255) | NOT NULL, UNIQUE |
| device_name | VARCHAR(255) | NULLABLE |
| device_type | VARCHAR(50) | NULLABLE |
| browser | VARCHAR(100) | NULLABLE |
| browser_version | VARCHAR(50) | NULLABLE |
| operating_system | VARCHAR(100) | NULLABLE |
| os_version | VARCHAR(50) | NULLABLE |
| ip_address | VARCHAR(45) | NULLABLE |
| location | VARCHAR(255) | NULLABLE |
| user_agent | TEXT | NULLABLE |
| is_active | BOOLEAN | NOT NULL, default true |
| is_trusted | BOOLEAN | NOT NULL, default false |
| last_active_at | TIMESTAMPTZ | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |

### 2.7 `mfa_secrets`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL, UNIQUE |
| secret_encrypted | VARCHAR(255) | NOT NULL |
| enabled | BOOLEAN | NOT NULL, default false |
| verified_at | TIMESTAMPTZ | NULLABLE |
| backup_codes_encrypted | TEXT | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |

### 2.8 `oauth_accounts`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| provider | VARCHAR(50) | NOT NULL |
| provider_user_id | VARCHAR(255) | NOT NULL |
| email | VARCHAR(255) | NULLABLE |
| name | VARCHAR(255) | NULLABLE |
| image_url | VARCHAR(500) | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |

**Unique constraint**: `(provider, provider_user_id)`

### 2.9 `verification_tokens`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| token_hash | VARCHAR(255) | NOT NULL, UNIQUE |
| type | VARCHAR(50) | NOT NULL (EMAIL_VERIFICATION, PASSWORD_RESET) |
| is_used | BOOLEAN | NOT NULL, default false |
| expires_at | TIMESTAMPTZ | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |

### 2.10 `password_history`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| password_hash | VARCHAR(255) | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |

### 2.11 `login_attempts`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NULLABLE |
| email | VARCHAR(255) | NOT NULL |
| ip_address | VARCHAR(45) | NOT NULL |
| device_info | TEXT | NULLABLE |
| success | BOOLEAN | NOT NULL, default false |
| failure_reason | VARCHAR(255) | NULLABLE |
| attempt_time | TIMESTAMPTZ | NULLABLE |
| attempted_at | TIMESTAMPTZ | NOT NULL |

### 2.12 `audit_logs`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users (ON DELETE SET NULL), NULLABLE |
| device_id | VARCHAR(255) | NULLABLE |
| action | VARCHAR(100) | NOT NULL |
| resource | VARCHAR(100) | NULLABLE |
| resource_type | VARCHAR(50) | NULLABLE |
| resource_id | VARCHAR(100) | NULLABLE |
| ip_address | VARCHAR(45) | NULLABLE |
| user_agent | TEXT | NULLABLE |
| details | TEXT | NULLABLE |
| details_json | JSONB | NULLABLE |
| success | BOOLEAN | NOT NULL, default true |
| created_at | TIMESTAMPTZ | NOT NULL |

### 2.13 `ip_whitelist`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| ip_address | VARCHAR(45) | NOT NULL, UNIQUE |
| description | VARCHAR(255) | NULLABLE |
| enabled | BOOLEAN | NOT NULL, default true |
| created_at | TIMESTAMPTZ | NOT NULL |

---

## 3. Tables — Booking Domain

### 3.1 `venues`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| name | VARCHAR(255) | NOT NULL |
| address | VARCHAR(500) | NULLABLE |
| city | VARCHAR(100) | NOT NULL |
| state | VARCHAR(100) | NULLABLE |
| country | VARCHAR(100) | NOT NULL, default 'US' |
| zip_code | VARCHAR(20) | NULLABLE |
| capacity | INT | NOT NULL |
| seat_map_config | JSONB | NULLABLE |
| image_url | VARCHAR(500) | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_venues_city(city)`, `idx_venues_country(country)`

### 3.2 `events`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| venue_id | UUID | FK → venues, NOT NULL |
| created_by | UUID | FK → users, NULLABLE |
| name | VARCHAR(500) | NOT NULL |
| description | TEXT | NULLABLE |
| artist_name | VARCHAR(255) | NULLABLE |
| category | event_category (PG enum) | NOT NULL, default 'CONCERT' |
| event_date | TIMESTAMPTZ | NOT NULL |
| doors_open_at | TIMESTAMPTZ | NULLABLE |
| status | event_status (PG enum) | NOT NULL, default 'DRAFT' |
| cover_image_url | VARCHAR(500) | NULLABLE |
| total_tickets | INT | NOT NULL, default 0 |
| available_tickets | INT | NOT NULL, default 0 |
| on_sale_at | TIMESTAMPTZ | NULLABLE |
| presale_at | TIMESTAMPTZ | NULLABLE |
| max_tickets_per_user | INT | NOT NULL, default 4 |
| queue_enabled | BOOLEAN | NOT NULL, default false |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_events_venue(venue_id)`, `idx_events_status(status)`, `idx_events_category(category)`, `idx_events_event_date(event_date)`, `idx_events_artist(artist_name)`, `idx_events_on_sale_at(on_sale_at)`, `idx_events_search` — GIN full-text on `(name, artist_name, description)`

### 3.3 `ticket_tiers`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| event_id | UUID | FK → events, NOT NULL |
| name | VARCHAR(100) | NOT NULL |
| description | VARCHAR(500) | NULLABLE |
| price | DECIMAL(10,2) | NOT NULL |
| currency | VARCHAR(3) | NOT NULL, default 'USD' |
| total_quantity | INT | NOT NULL |
| available_quantity | INT | NOT NULL |
| max_per_user | INT | NOT NULL, default 4 |
| sort_order | INT | NOT NULL, default 0 |
| **version** | **BIGINT** | **NOT NULL, @Version (optimistic lock)** |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_ticket_tiers_event(event_id)`

### 3.4 `seats`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| venue_id | UUID | FK → venues, NOT NULL |
| event_id | UUID | FK → events, NULLABLE |
| tier_id | UUID | FK → ticket_tiers, NULLABLE |
| section | VARCHAR(50) | NOT NULL |
| row_name | VARCHAR(10) | NOT NULL |
| seat_number | INT | NOT NULL |
| status | seat_status (PG enum) | NOT NULL, default 'AVAILABLE' |
| price_override | DECIMAL(10,2) | NULLABLE |
| **version** | **BIGINT** | **NOT NULL, @Version (optimistic lock)** |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_seats_venue(venue_id)`, `idx_seats_event(event_id)`, `idx_seats_tier(tier_id)`, `idx_seats_section(event_id, section)`
**Unique**: `uk_seats_event_section_row_number(event_id, section, row_name, seat_number)`

### 3.5 `reservations`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| event_id | UUID | FK → events, NOT NULL |
| status | reservation_status (PG enum) | NOT NULL, default 'PENDING' |
| total_amount | DECIMAL(10,2) | NOT NULL, default 0 |
| currency | VARCHAR(3) | NOT NULL, default 'USD' |
| ticket_count | INT | NOT NULL, default 0 |
| expires_at | TIMESTAMPTZ | NOT NULL |
| confirmed_at | TIMESTAMPTZ | NULLABLE |
| cancelled_at | TIMESTAMPTZ | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_reservations_user(user_id)`, `idx_reservations_event(event_id)`, `idx_reservations_status(status)`, `idx_reservations_expires(expires_at) WHERE status='PENDING'` (partial index)

### 3.6 `reservation_items`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| reservation_id | UUID | FK → reservations, NOT NULL |
| seat_id | UUID | FK → seats, NULLABLE |
| tier_id | UUID | FK → ticket_tiers, NOT NULL |
| price_at_booking | DECIMAL(10,2) | NOT NULL |
| status | VARCHAR(20) | NOT NULL, default 'PENDING' |
| created_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_reservation_items_reservation(reservation_id)`, `idx_reservation_items_seat(seat_id)`

### 3.7 `payments`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| reservation_id | UUID | FK → reservations, NOT NULL |
| user_id | UUID | FK → users, NOT NULL |
| amount | DECIMAL(10,2) | NOT NULL |
| currency | VARCHAR(3) | NOT NULL, default 'USD' |
| provider | VARCHAR(50) | NOT NULL, default 'STRIPE' |
| provider_payment_id | VARCHAR(255) | NULLABLE |
| provider_client_secret | VARCHAR(500) | NULLABLE |
| status | payment_status (PG enum) | NOT NULL, default 'PENDING' |
| failure_reason | VARCHAR(500) | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |
| completed_at | TIMESTAMPTZ | NULLABLE |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_payments_reservation(reservation_id)`, `idx_payments_user(user_id)`, `idx_payments_status(status)`, `idx_payments_provider_id(provider_payment_id)`

### 3.8 `queue_entries`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| event_id | UUID | FK → events, NOT NULL |
| queue_token | VARCHAR(255) | NOT NULL, UNIQUE |
| position | INT | NOT NULL, default 0 |
| status | queue_status (PG enum) | NOT NULL, default 'WAITING' |
| joined_at | TIMESTAMPTZ | NOT NULL |
| activated_at | TIMESTAMPTZ | NULLABLE |
| expires_at | TIMESTAMPTZ | NULLABLE |
| completed_at | TIMESTAMPTZ | NULLABLE |

**Indexes**: `idx_queue_entries_event_status(event_id, status)`, `idx_queue_entries_token(queue_token)`, `idx_queue_entries_position(event_id, position)`
**Unique**: `uk_queue_entries_user_event(user_id, event_id)`

### 3.9 `booking_audit_logs`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NULLABLE |
| event_id | UUID | FK → events, NULLABLE |
| action | VARCHAR(100) | NOT NULL |
| resource_type | VARCHAR(50) | NULLABLE |
| resource_id | VARCHAR(255) | NULLABLE |
| details_json | JSONB | NULLABLE |
| ip_address | VARCHAR(45) | NULLABLE |
| user_agent | TEXT | NULLABLE |
| success | BOOLEAN | NOT NULL, default true |
| created_at | TIMESTAMPTZ | NOT NULL |

**Indexes**: `idx_booking_audit_user(user_id)`, `idx_booking_audit_event(event_id)`, `idx_booking_audit_action(action)`, `idx_booking_audit_created(created_at)`

---

## 4. Tables — Dynamic Pricing (V12, no JPA entity yet)

### 4.1 `pricing_rules`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| event_id | UUID | FK → events, NOT NULL |
| tier_id | UUID | FK → ticket_tiers, NULLABLE |
| rule_type | VARCHAR(50) | NOT NULL |
| parameters | JSONB | NOT NULL |
| min_price | DECIMAL(10,2) | NOT NULL |
| max_price | DECIMAL(10,2) | NOT NULL |
| base_price | DECIMAL(10,2) | NOT NULL |
| priority | INT | NOT NULL, default 0 |
| is_active | BOOLEAN | NOT NULL, default true |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**CHECK**: `min_price <= base_price AND base_price <= max_price AND min_price >= 0`

### 4.2 `price_history`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| event_id | UUID | FK → events, NOT NULL |
| tier_id | UUID | FK → ticket_tiers, NOT NULL |
| rule_id | UUID | FK → pricing_rules, NULLABLE |
| old_price | DECIMAL(10,2) | NOT NULL |
| new_price | DECIMAL(10,2) | NOT NULL |
| trigger_reason | VARCHAR(100) | NOT NULL |
| demand_score | DECIMAL(5,4) | NULLABLE |
| inventory_pct | DECIMAL(5,2) | NULLABLE |
| metadata | JSONB | NULLABLE |
| created_at | TIMESTAMPTZ | NOT NULL |

### 4.3 `price_locks`

| Column | Type | Constraints |
|--------|------|-------------|
| id | UUID | PK |
| user_id | UUID | FK → users, NOT NULL |
| event_id | UUID | FK → events, NOT NULL |
| tier_id | UUID | FK → ticket_tiers, NOT NULL |
| locked_price | DECIMAL(10,2) | NOT NULL |
| quantity | INT | NOT NULL, CHECK 1-10 |
| expires_at | TIMESTAMPTZ | NOT NULL |
| used | BOOLEAN | NOT NULL, default false |
| created_at | TIMESTAMPTZ | NOT NULL |

**Unique**: Active lock per `(user_id, event_id, tier_id)` WHERE `used = false AND expires_at > now()`

---

## 5. Concurrency Controls

| Mechanism | Table | Column/Query |
|-----------|-------|-------------|
| **@Version (Optimistic Lock)** | `ticket_tiers` | `version` column |
| **@Version (Optimistic Lock)** | `seats` | `version` column |
| **Pessimistic Write Lock** | `seats` | `@Lock(PESSIMISTIC_WRITE)` on `findAvailableSeatsForUpdate()` |
| **Atomic Conditional Update** | `events` | `decrementAvailableTickets WHERE available >= count` |
| **Optimistic Lock in Query** | `ticket_tiers` | `decrementAvailableQuantity WHERE version = :version` |
| **Partial Index** | `reservations` | `idx_reservations_expires WHERE status='PENDING'` |

---

## 6. Migration History

| Version | Name | Description |
|---------|------|-------------|
| V1 | init_schema | Core auth tables: users, roles, permissions, devices, tokens, MFA, OAuth, audit |
| V2 | seed_data | Seed roles (USER, ADMIN, MODERATOR), 16 permissions, role-permission mappings |
| V3 | add_missing_audit_columns | Add device_id, resource_type, resource_id, details_json, success to audit_logs |
| V4 | add_missing_login_attempt_columns | Add user_id FK, device_info, failure_reason, attempted_at to login_attempts |
| V5 | add_user_role_alias | Add USER/ADMIN role aliases without ROLE_ prefix |
| V6 | fix_users_table_columns | Drop legacy password column, add max_devices, email_verified_at, password_changed_at |
| V7 | fix_password_history_column | Drop legacy password column from password_history |
| V8 | fix_verification_tokens_column | Drop legacy token/verified columns |
| V9 | fix_verification_tokens_type_column | Drop legacy token_type column |
| V10 | ticket_booking_schema | Full ticketing system: venues, events, tiers, seats, reservations, payments, queue, PG enums, GIN index |
| V11 | ticket_seed_data | Sample data: 5 venues, 6 events, ticket tiers, 400 seats |
| V12 | dynamic_pricing_schema | Dynamic pricing: pricing_rules, price_history, price_locks with CHECK constraints |

---

## 7. PostgreSQL Enums

```sql
CREATE TYPE event_category AS ENUM ('CONCERT','SPORTS','THEATER','COMEDY','FESTIVAL','OTHER');
CREATE TYPE event_status AS ENUM ('DRAFT','PUBLISHED','ON_SALE','SOLD_OUT','CANCELLED','COMPLETED');
CREATE TYPE reservation_status AS ENUM ('PENDING','CONFIRMED','EXPIRED','CANCELLED');
CREATE TYPE payment_status AS ENUM ('PENDING','PROCESSING','COMPLETED','FAILED','REFUNDED');
CREATE TYPE seat_status AS ENUM ('AVAILABLE','RESERVED','SOLD','BLOCKED');
CREATE TYPE queue_status AS ENUM ('WAITING','ACTIVE','EXPIRED','COMPLETED');
```

---

## 8. Key Repository Queries

### Anti-Oversell Queries

```sql
-- Atomic ticket decrement (returns 0 if not enough)
UPDATE events SET available_tickets = available_tickets - :count
WHERE id = :eventId AND available_tickets >= :count;

-- Optimistic lock tier decrement
UPDATE ticket_tiers SET available_quantity = available_quantity - :count, version = version + 1
WHERE id = :tierId AND version = :version AND available_quantity >= :count;

-- Pessimistic lock on specific seats
SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.id IN :seatIds AND s.status = 'AVAILABLE'
FOR UPDATE;  -- PostgreSQL row-level lock

-- Pessimistic lock on GA seats (first N available)
SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.tier.id = :tierId AND s.status = 'AVAILABLE'
ORDER BY s.section, s.rowName, s.seatNumber
FOR UPDATE;  -- LIMIT via Pageable
```

### Expiry & Cleanup Queries

```sql
-- Find expired pending reservations
SELECT r FROM Reservation r WHERE r.status = 'PENDING' AND r.expiresAt < :now;

-- Expire active queue entries
UPDATE queue_entries SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND expires_at < :now;

-- Delete expired verification tokens
DELETE FROM verification_tokens WHERE expires_at < :now;
```
