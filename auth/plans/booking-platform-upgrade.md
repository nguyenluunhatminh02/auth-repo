# Booking Platform Upgrade Plan
## Dynamic Pricing + Resale Marketplace + Fraud Detection

> **Combines 3 major features** into a cohesive platform upgrade that transforms
> the current ticket booking system into an enterprise-grade, intelligent booking platform.

---

## 1. High-Level Architecture

```mermaid
flowchart TB
    subgraph Frontend
        UI[React Frontend]
        AD[Admin Dashboard]
    end

    subgraph API Layer
        EC[EventController]
        BC[BookingController]
        PC[PaymentController]
        PRC[PricingController - NEW]
        RC[ResaleController - NEW]
        FC[FraudController - NEW]
        ANC[AnalyticsController - NEW]
    end

    subgraph Core Services
        RS[ReservationService]
        PS[PaymentService]
        QS[QueueService]
        ES[EventService]
    end

    subgraph New Services
        DPS[DynamicPricingService]
        RMS[ResaleMarketplaceService]
        WLS[WaitlistService]
        FDS[FraudDetectionService]
        ANS[AnalyticsService]
        NTS[NotificationService]
    end

    subgraph Infrastructure
        PG[(PostgreSQL)]
        RD[(Redis)]
        KF[Kafka]
        WS[WebSocket]
    end

    UI --> API Layer
    AD --> API Layer
    API Layer --> Core Services
    API Layer --> New Services
    Core Services --> Infrastructure
    New Services --> Infrastructure
    New Services --> Core Services
```

---

## 2. Feature Breakdown

### 2.1 Dynamic Pricing Engine

The pricing engine adjusts ticket prices in real-time based on demand signals,
inventory levels, and time-to-event decay curves.

#### Architecture

```mermaid
flowchart LR
    subgraph Demand Signals
        S1[Ticket Sales Velocity]
        S2[Queue Length]
        S3[Time to Event]
        S4[Inventory Level]
        S5[Page View Count]
    end

    subgraph Pricing Engine
        PE[PricingRuleEngine]
        PC2[PriceCalculator]
        PH[PriceHistoryTracker]
    end

    subgraph Output
        RC2[Redis Price Cache]
        WS2[WebSocket Price Push]
        KE[Kafka: price.changed]
    end

    Demand Signals --> PE
    PE --> PC2
    PC2 --> PH
    PC2 --> Output
```

#### Database Schema - New Tables

```sql
-- Pricing rules per event/tier
CREATE TABLE pricing_rules (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID NOT NULL REFERENCES events(id),
    tier_id UUID REFERENCES ticket_tiers(id),
    rule_type VARCHAR(50) NOT NULL,
    -- DEMAND_SURGE, TIME_DECAY, INVENTORY_THRESHOLD, MANUAL_OVERRIDE
    base_price DECIMAL(10,2) NOT NULL,
    min_price DECIMAL(10,2) NOT NULL,
    max_price DECIMAL(10,2) NOT NULL,
    parameters JSONB NOT NULL DEFAULT '{}',
    priority INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Price history for analytics
CREATE TABLE price_history (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID NOT NULL REFERENCES events(id),
    tier_id UUID NOT NULL REFERENCES ticket_tiers(id),
    old_price DECIMAL(10,2) NOT NULL,
    new_price DECIMAL(10,2) NOT NULL,
    trigger_reason VARCHAR(100) NOT NULL,
    demand_score DECIMAL(5,2),
    inventory_pct DECIMAL(5,2),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Price locks - user can lock a price for N minutes
CREATE TABLE price_locks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id),
    event_id UUID NOT NULL REFERENCES events(id),
    tier_id UUID NOT NULL REFERENCES ticket_tiers(id),
    locked_price DECIMAL(10,2) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1,
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

#### Key Classes

| Class | Package | Purpose |
|-------|---------|---------|
| `DynamicPricingService` | service | Core pricing engine with rule evaluation |
| `PricingRuleEngine` | service.pricing | Evaluates pricing rules against demand signals |
| `DemandSignalCollector` | service.pricing | Aggregates demand data from Redis counters |
| `PriceCalculator` | service.pricing | Applies rules to compute final price |
| `PricingController` | controller | REST API for pricing admin + price locks |
| `PricingRule` | entity | JPA entity for pricing rules |
| `PriceHistory` | entity | JPA entity for price audit trail |
| `PriceLock` | entity | JPA entity for user price locks |

#### Pricing Rule Types

| Rule Type | Description | Parameters JSON |
|-----------|-------------|-----------------|
| `DEMAND_SURGE` | Price increases when sales velocity exceeds threshold | `{thresholdPerMinute: 10, multiplier: 1.3, cooldownMinutes: 5}` |
| `TIME_DECAY` | Price changes as event date approaches | `{daysOut: [30, 14, 7, 1], multipliers: [0.85, 1.0, 1.2, 1.5]}` |
| `INVENTORY_THRESHOLD` | Price changes based on remaining inventory percentage | `{thresholds: [{pct: 50, mult: 1.1}, {pct: 25, mult: 1.3}, {pct: 10, mult: 1.5}]}` |
| `MANUAL_OVERRIDE` | Admin sets a fixed price override | `{fixedPrice: 150.00, reason: "Flash sale"}` |

#### API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/pricing/{eventId}` | Get current prices for all tiers |
| GET | `/api/v1/pricing/{eventId}/history` | Price history chart data |
| POST | `/api/v1/pricing/lock` | Lock a price for N minutes |
| POST | `/api/v1/pricing/rules` | Create pricing rule (Admin) |
| PUT | `/api/v1/pricing/rules/{ruleId}` | Update pricing rule (Admin) |
| DELETE | `/api/v1/pricing/rules/{ruleId}` | Delete pricing rule (Admin) |

---

### 2.2 Waitlist & Resale Marketplace

A secure secondary marketplace where users can resell confirmed tickets with
anti-scalping protections and automatic waitlist matching.

#### Architecture

```mermaid
flowchart TB
    subgraph Seller Flow
        S1[User owns confirmed ticket]
        S2[List for resale]
        S3[Set price - max 120% cap]
        S4[Listing goes live]
    end

    subgraph Buyer Flow
        B1[Browse resale listings]
        B2[Join waitlist for sold-out event]
        B3[Auto-match notification]
        B4[Purchase resale ticket]
    end

    subgraph System
        ML[Marketplace Listing Service]
        WL[Waitlist Matching Engine]
        TT[Ticket Transfer Service]
        ES2[Escrow Payment - Stripe Connect]
    end

    S1 --> S2 --> S3 --> S4
    S4 --> ML
    B1 --> ML
    B2 --> WL
    ML --> WL
    WL --> B3
    B3 --> B4
    B4 --> ES2
    ES2 --> TT
```

#### Database Schema - New Tables

```sql
-- Resale listings
CREATE TABLE resale_listings (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    seller_id UUID NOT NULL REFERENCES users(id),
    reservation_id UUID NOT NULL REFERENCES reservations(id),
    reservation_item_id UUID NOT NULL REFERENCES reservation_items(id),
    event_id UUID NOT NULL REFERENCES events(id),
    tier_id UUID NOT NULL REFERENCES ticket_tiers(id),
    original_price DECIMAL(10,2) NOT NULL,
    asking_price DECIMAL(10,2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    -- ACTIVE, SOLD, CANCELLED, EXPIRED
    listed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    sold_at TIMESTAMPTZ,
    buyer_id UUID REFERENCES users(id),
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_resale_event ON resale_listings(event_id, status);
CREATE INDEX idx_resale_seller ON resale_listings(seller_id);

-- Waitlist entries
CREATE TABLE waitlist_entries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id),
    event_id UUID NOT NULL REFERENCES events(id),
    tier_id UUID REFERENCES ticket_tiers(id),
    max_price DECIMAL(10,2),
    quantity INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'WAITING',
    -- WAITING, OFFERED, ACCEPTED, EXPIRED, CANCELLED
    offered_listing_id UUID REFERENCES resale_listings(id),
    offer_expires_at TIMESTAMPTZ,
    position INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_waitlist_user_event UNIQUE(user_id, event_id)
);

CREATE INDEX idx_waitlist_event ON waitlist_entries(event_id, status);

-- Ticket transfers (ownership change log)
CREATE TABLE ticket_transfers (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    listing_id UUID NOT NULL REFERENCES resale_listings(id),
    from_user_id UUID NOT NULL REFERENCES users(id),
    to_user_id UUID NOT NULL REFERENCES users(id),
    reservation_item_id UUID NOT NULL REFERENCES reservation_items(id),
    transfer_price DECIMAL(10,2) NOT NULL,
    platform_fee DECIMAL(10,2) NOT NULL DEFAULT 0,
    seller_payout DECIMAL(10,2) NOT NULL,
    stripe_transfer_id VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    -- PENDING, COMPLETED, FAILED, REVERSED
    transferred_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Seller reputation
CREATE TABLE seller_ratings (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    seller_id UUID NOT NULL REFERENCES users(id),
    buyer_id UUID NOT NULL REFERENCES users(id),
    transfer_id UUID NOT NULL REFERENCES ticket_transfers(id),
    rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

#### Key Classes

| Class | Package | Purpose |
|-------|---------|---------|
| `ResaleMarketplaceService` | service | Listing creation, price cap enforcement |
| `WaitlistService` | service | Waitlist management + auto-matching |
| `TicketTransferService` | service | Secure ownership transfer + QR regen |
| `EscrowPaymentService` | service | Stripe Connect escrow for resales |
| `ResaleController` | controller | REST API for marketplace |
| `WaitlistController` | controller | REST API for waitlist |
| `ResaleListing` | entity | JPA entity |
| `WaitlistEntry` | entity | JPA entity |
| `TicketTransfer` | entity | JPA entity |

#### Anti-Scalping Rules

| Rule | Implementation |
|------|---------------|
| Price cap | `asking_price <= original_price * 1.2` (configurable per event) |
| Identity verification | Seller must have verified email + phone |
| Cooldown | Cannot relist a ticket within 24h of purchase |
| Velocity limit | Max 2 active listings per user per event |
| Bot protection | Listing creation requires CAPTCHA for accounts < 30 days old |

#### API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/resale/{eventId}` | Browse resale listings for event |
| POST | `/api/v1/resale/list` | Create resale listing |
| POST | `/api/v1/resale/{listingId}/buy` | Purchase resale ticket |
| DELETE | `/api/v1/resale/{listingId}` | Cancel listing |
| POST | `/api/v1/waitlist/{eventId}/join` | Join waitlist |
| GET | `/api/v1/waitlist/{eventId}/position` | Check waitlist position |
| POST | `/api/v1/waitlist/{offerId}/accept` | Accept waitlist offer |
| DELETE | `/api/v1/waitlist/{eventId}` | Leave waitlist |

---

### 2.3 Real-time Analytics & Fraud Detection

Admin-facing analytics dashboard with real-time fraud detection for booking abuse.

#### Architecture

```mermaid
flowchart TB
    subgraph Kafka Events
        K1[booking.reserved]
        K2[booking.confirmed]
        K3[booking.cancelled]
        K4[payment.completed]
        K5[queue.joined]
        K6[resale.listed]
    end

    subgraph Fraud Detection Pipeline
        FE[FraudEventConsumer]
        RS2[RiskScorer]
        VE[VelocityEngine - Redis]
        DF[DeviceFingerprint]
        IP[IP Intelligence]
    end

    subgraph Risk Actions
        BL[Block + Ban]
        CP[CAPTCHA Challenge]
        AL[Alert Admin]
        LG[Log for Review]
    end

    subgraph Analytics Pipeline
        AC[AnalyticsConsumer]
        MA[MetricsAggregator - Redis]
        TS[TimeSeriesStore]
    end

    subgraph Dashboard
        RT[Real-time Metrics - WebSocket]
        CH[Charts + Graphs]
        FR[Fraud Review Queue]
        GH[Geo Heat Map]
    end

    Kafka Events --> FE
    Kafka Events --> AC
    FE --> RS2
    RS2 --> VE
    RS2 --> DF
    RS2 --> IP
    RS2 --> Risk Actions
    AC --> MA
    MA --> TS
    TS --> Dashboard
    MA --> RT
```

#### Database Schema - New Tables

```sql
-- Fraud signals and risk scores
CREATE TABLE fraud_signals (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id),
    event_id UUID REFERENCES events(id),
    signal_type VARCHAR(50) NOT NULL,
    -- VELOCITY_SPIKE, DEVICE_MISMATCH, IP_ANOMALY, BOT_PATTERN,
    -- BULK_PURCHASE, PAYMENT_FRAUD, RESALE_ABUSE
    risk_score DECIMAL(5,2) NOT NULL,
    details JSONB NOT NULL DEFAULT '{}',
    action_taken VARCHAR(50),
    -- NONE, CAPTCHA, BLOCK, BAN, ALERT
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_by UUID REFERENCES users(id),
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fraud_user ON fraud_signals(user_id);
CREATE INDEX idx_fraud_event ON fraud_signals(event_id);
CREATE INDEX idx_fraud_unresolved ON fraud_signals(resolved, created_at)
    WHERE resolved = FALSE;

-- User risk profiles (aggregated)
CREATE TABLE user_risk_profiles (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    overall_risk_score DECIMAL(5,2) NOT NULL DEFAULT 0,
    total_signals INTEGER NOT NULL DEFAULT 0,
    is_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    blocked_reason VARCHAR(255),
    blocked_at TIMESTAMPTZ,
    notes TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Analytics snapshots (periodic aggregates)
CREATE TABLE analytics_snapshots (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID REFERENCES events(id),
    snapshot_type VARCHAR(50) NOT NULL,
    -- HOURLY, DAILY, EVENT_SUMMARY
    metrics JSONB NOT NULL,
    period_start TIMESTAMPTZ NOT NULL,
    period_end TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_analytics_event ON analytics_snapshots(event_id, snapshot_type);
CREATE INDEX idx_analytics_period ON analytics_snapshots(period_start, period_end);
```

#### Key Classes

| Class | Package | Purpose |
|-------|---------|---------|
| `FraudDetectionService` | service.fraud | Core fraud scoring engine |
| `VelocityCheckService` | service.fraud | Redis-based velocity tracking |
| `DeviceFingerprintAnalyzer` | service.fraud | Cross-reference device patterns |
| `IpIntelligenceService` | service.fraud | IP reputation + geo analysis |
| `RiskScorer` | service.fraud | Composite risk score calculator |
| `FraudEventConsumer` | kafka | Kafka consumer for real-time fraud checks |
| `AnalyticsService` | service | Metrics aggregation + queries |
| `AnalyticsConsumer` | kafka | Kafka consumer for analytics pipeline |
| `FraudController` | controller | Admin API for fraud review |
| `AnalyticsController` | controller | Admin API for dashboards |

#### Fraud Detection Rules

| Rule | Trigger | Risk Score | Action |
|------|---------|-----------|--------|
| Velocity spike | > 5 reservations in 1 minute from same IP | 80 | Block + Alert |
| Device mismatch | Different device fingerprint from registration | 30 | Log |
| Bulk purchase | Attempting > max_per_user across accounts from same device | 90 | Ban + Alert |
| Payment churn | > 3 failed payments in 10 minutes | 60 | CAPTCHA |
| Resale abuse | Listing > 10 tickets across events in 24h | 70 | Block listings |
| New account rush | Account < 1h old attempting high-demand purchase | 40 | CAPTCHA |
| IP blacklist | Known proxy/VPN/datacenter IP | 50 | CAPTCHA |
| Bot pattern | Inhuman click timing, no mouse movement | 85 | Block |

#### Real-time Dashboard Metrics

| Metric | Source | Update Frequency |
|--------|--------|-----------------|
| Tickets sold / minute | Redis counter | Real-time via WebSocket |
| Revenue today | Redis accumulator | Every 10 seconds |
| Active queue size | Redis sorted set | Real-time via WebSocket |
| Conversion funnel | Kafka events | Every 30 seconds |
| Fraud alerts pending | PostgreSQL | Every 15 seconds |
| Top events by revenue | Redis sorted set | Every minute |
| Geographic distribution | Kafka + IP lookup | Every minute |
| Average checkout time | Redis histogram | Every minute |

#### API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/admin/analytics/dashboard` | Real-time dashboard data |
| GET | `/api/v1/admin/analytics/events/{eventId}` | Event-specific analytics |
| GET | `/api/v1/admin/analytics/revenue` | Revenue reports |
| GET | `/api/v1/admin/analytics/funnel/{eventId}` | Conversion funnel data |
| GET | `/api/v1/admin/fraud/signals` | Fraud signal queue |
| POST | `/api/v1/admin/fraud/signals/{id}/resolve` | Resolve fraud signal |
| POST | `/api/v1/admin/fraud/users/{userId}/block` | Block user |
| POST | `/api/v1/admin/fraud/users/{userId}/unblock` | Unblock user |
| GET | `/api/v1/admin/fraud/users/{userId}/profile` | User risk profile |

---

## 3. Kafka Topic Design

| Topic | Producer | Consumer | Purpose |
|-------|----------|----------|---------|
| `booking.reserved` | ReservationService | FraudConsumer, AnalyticsConsumer | New reservation created |
| `booking.confirmed` | PaymentService | AnalyticsConsumer, NotificationService | Booking confirmed after payment |
| `booking.cancelled` | ReservationService | AnalyticsConsumer, WaitlistService | Reservation cancelled |
| `price.changed` | DynamicPricingService | Frontend via WebSocket | Price update event |
| `resale.listed` | ResaleMarketplaceService | WaitlistService, FraudConsumer | New resale listing |
| `resale.sold` | ResaleMarketplaceService | AnalyticsConsumer, NotificationService | Resale completed |
| `fraud.signal` | FraudDetectionService | AdminNotificationService | New fraud signal |
| `waitlist.offered` | WaitlistService | NotificationService | Waitlist offer sent |

---

## 4. Redis Key Design

```
# Dynamic Pricing
pricing:demand:{eventId}:{tierId}     → Counter (sales per window)
pricing:views:{eventId}               → HyperLogLog (unique page views)
pricing:current:{eventId}:{tierId}    → Hash {price, updatedAt}
pricing:lock:{userId}:{eventId}       → String (locked price TTL)

# Fraud Detection
fraud:velocity:ip:{ip}                → Counter (requests per minute, TTL 60s)
fraud:velocity:user:{userId}          → Counter (actions per minute, TTL 60s)
fraud:velocity:device:{fingerprint}   → Counter (TTL 60s)
fraud:blocked:ip:{ip}                 → String (blocked flag, TTL varies)
fraud:blocked:user:{userId}           → String (blocked flag)

# Analytics
analytics:sales:today                 → Counter
analytics:revenue:today               → String (accumulated BigDecimal)
analytics:sales:event:{eventId}       → Counter
analytics:funnel:{eventId}            → Hash {views, queue, reserve, pay, confirm}
analytics:top-events                  → Sorted Set (by revenue)
analytics:geo:{eventId}               → Hash {country → count}

# Waitlist
waitlist:event:{eventId}              → Sorted Set (userId → position)
waitlist:counter:{eventId}            → Counter (position generator)
```

---

## 5. Frontend Pages - New & Updated

| Page | Type | Description |
|------|------|-------------|
| `EventDetailPage` | UPDATE | Show dynamic price, price history chart, price lock button |
| `ResaleListingsPage` | NEW | Browse resale tickets for an event |
| `CreateListingPage` | NEW | Form to list ticket for resale |
| `WaitlistPage` | NEW | Join/check waitlist status |
| `AdminDashboardPage` | NEW | Real-time sales metrics, charts |
| `AdminFraudPage` | NEW | Fraud signal review queue |
| `AdminPricingPage` | NEW | Configure pricing rules per event |
| `PriceHistoryChart` | NEW COMPONENT | Line chart showing price over time |
| `FraudAlertBanner` | NEW COMPONENT | In-app notification for fraud blocks |

---

## 6. Implementation Phases

### Phase 1: Dynamic Pricing Engine
- [ ] Create `V12__dynamic_pricing_schema.sql` migration
- [ ] Create `PricingRule`, `PriceHistory`, `PriceLock` entities
- [ ] Create repositories for new entities
- [ ] Implement `DemandSignalCollector` - Redis counters for demand tracking
- [ ] Implement `PricingRuleEngine` - evaluate rules against signals
- [ ] Implement `PriceCalculator` - compute final price with min/max bounds
- [ ] Implement `DynamicPricingService` - orchestrator + scheduled recalculation
- [ ] Implement `PricingController` - admin CRUD for rules + user price locks
- [ ] Add Kafka producer for `price.changed` events
- [ ] Add WebSocket topic `/topic/pricing/{eventId}` for live price updates
- [ ] Update `ReservationService` to respect price locks during checkout
- [ ] Frontend: price display with live updates on EventDetailPage
- [ ] Frontend: price history chart component
- [ ] Frontend: admin pricing rules management page

### Phase 2: Waitlist & Resale Marketplace
- [ ] Create `V13__resale_marketplace_schema.sql` migration
- [ ] Create `ResaleListing`, `WaitlistEntry`, `TicketTransfer`, `SellerRating` entities
- [ ] Create repositories for new entities
- [ ] Implement `ResaleMarketplaceService` - listing CRUD + price cap enforcement
- [ ] Implement `WaitlistService` - Redis sorted set + auto-matching engine
- [ ] Implement `TicketTransferService` - ownership transfer + QR regeneration
- [ ] Implement `EscrowPaymentService` - Stripe Connect integration for payouts
- [ ] Implement `ResaleController` - buyer/seller REST API
- [ ] Implement `WaitlistController` - join/check/accept REST API
- [ ] Add Kafka consumers: cancelled booking triggers waitlist offer
- [ ] Add Kafka consumers: resale listing triggers waitlist match
- [ ] Add anti-scalping validation rules
- [ ] Email templates: waitlist offer, ticket transfer, resale confirmation
- [ ] Frontend: resale listings page with filters
- [ ] Frontend: create listing form with price cap indicator
- [ ] Frontend: waitlist join/status page

### Phase 3: Fraud Detection & Analytics
- [ ] Create `V14__fraud_analytics_schema.sql` migration
- [ ] Create `FraudSignal`, `UserRiskProfile`, `AnalyticsSnapshot` entities
- [ ] Create repositories for new entities
- [ ] Implement `VelocityCheckService` - Redis sliding window counters
- [ ] Implement `DeviceFingerprintAnalyzer` - integrate with existing UserDevice
- [ ] Implement `IpIntelligenceService` - IP reputation checks
- [ ] Implement `RiskScorer` - composite scoring from all signals
- [ ] Implement `FraudDetectionService` - orchestrator + action dispatcher
- [ ] Implement `FraudEventConsumer` - Kafka consumer for all booking events
- [ ] Implement `AnalyticsService` - metrics queries + aggregation
- [ ] Implement `AnalyticsConsumer` - Kafka consumer for metrics pipeline
- [ ] Implement `FraudController` - admin API for review/block/unblock
- [ ] Implement `AnalyticsController` - admin API for dashboard data
- [ ] Add fraud check middleware to ReservationService and ResaleService
- [ ] Scheduled job: hourly/daily analytics snapshot generation
- [ ] Frontend: admin real-time dashboard with charts
- [ ] Frontend: admin fraud review queue with resolve/block actions
- [ ] Frontend: geo heat map visualization

---

## 7. Integration Points with Existing Code

| Existing File | Modification Needed |
|--------------|---------------------|
| `ReservationService` | Add fraud check before reservation; respect price locks; emit richer Kafka events |
| `PaymentService` | Support Stripe Connect for resale payouts; emit payment events for analytics |
| `QueueService` | Feed queue metrics to analytics; integrate with demand signal collector |
| `EventController` | Add pricing endpoint delegation; resale count in event response |
| `BookingController` | Add fraud risk header in response for frontend CAPTCHA triggers |
| `SecurityConfig` | Add admin endpoint security for fraud/analytics APIs |
| `KafkaConfig` | Add new topics for pricing, resale, fraud, waitlist |
| `WebSocketConfig` | Add pricing and analytics WebSocket destinations |
| `TicketProperties` | Add pricing, resale, fraud configuration properties |

---

## 8. Configuration Properties (New)

```yaml
ticket:
  pricing:
    enabled: true
    recalculation-interval-seconds: 30
    default-min-multiplier: 0.7
    default-max-multiplier: 2.0
    price-lock-duration-minutes: 10
    demand-window-minutes: 5

  resale:
    enabled: true
    max-price-multiplier: 1.2
    platform-fee-percentage: 5.0
    listing-expiry-days: 30
    cooldown-after-purchase-hours: 24
    max-active-listings-per-user: 10

  fraud:
    enabled: true
    velocity-window-seconds: 60
    max-reservations-per-minute: 5
    max-failed-payments-per-window: 3
    new-account-threshold-hours: 1
    auto-block-risk-score: 80
    captcha-risk-score: 40
    alert-risk-score: 60

  analytics:
    snapshot-interval-minutes: 60
    dashboard-refresh-seconds: 10
    retention-days: 90
```
