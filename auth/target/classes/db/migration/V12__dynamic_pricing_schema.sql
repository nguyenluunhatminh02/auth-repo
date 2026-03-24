-- V12__dynamic_pricing_schema.sql
-- Dynamic pricing engine schema for real-time ticket price adjustments

-- Create pricing rule type enum
DO $$ BEGIN
    CREATE TYPE pricing_rule_type AS ENUM (
        'DEMAND_SURGE', 'TIME_DECAY', 'INVENTORY_THRESHOLD', 'MANUAL_OVERRIDE'
    );
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- Pricing rules per event/tier
CREATE TABLE IF NOT EXISTS pricing_rules (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID NOT NULL,
    tier_id UUID,
    rule_type VARCHAR(50) NOT NULL,
    base_price DECIMAL(10, 2) NOT NULL,
    min_price DECIMAL(10, 2) NOT NULL,
    max_price DECIMAL(10, 2) NOT NULL,
    parameters JSONB NOT NULL DEFAULT '{}',
    priority INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pricing_rules_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_pricing_rules_tier FOREIGN KEY (tier_id) REFERENCES ticket_tiers(id) ON DELETE CASCADE,
    CONSTRAINT chk_pricing_rules_prices CHECK (min_price <= base_price AND base_price <= max_price AND min_price > 0)
);

CREATE INDEX idx_pricing_rules_event ON pricing_rules(event_id);
CREATE INDEX idx_pricing_rules_tier ON pricing_rules(tier_id);
CREATE INDEX idx_pricing_rules_active ON pricing_rules(event_id, is_active) WHERE is_active = TRUE;

-- Price history for analytics and audit trail
CREATE TABLE IF NOT EXISTS price_history (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID NOT NULL,
    tier_id UUID NOT NULL,
    old_price DECIMAL(10, 2) NOT NULL,
    new_price DECIMAL(10, 2) NOT NULL,
    trigger_reason VARCHAR(100) NOT NULL,
    rule_id UUID,
    demand_score DECIMAL(5, 2),
    inventory_pct DECIMAL(5, 2),
    metadata JSONB DEFAULT '{}',
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_price_history_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_price_history_tier FOREIGN KEY (tier_id) REFERENCES ticket_tiers(id) ON DELETE CASCADE,
    CONSTRAINT fk_price_history_rule FOREIGN KEY (rule_id) REFERENCES pricing_rules(id) ON DELETE SET NULL
);

CREATE INDEX idx_price_history_event ON price_history(event_id);
CREATE INDEX idx_price_history_tier ON price_history(tier_id);
CREATE INDEX idx_price_history_recorded ON price_history(recorded_at);
CREATE INDEX idx_price_history_event_tier_time ON price_history(event_id, tier_id, recorded_at DESC);

-- Price locks - user can lock a price for N minutes before checkout
CREATE TABLE IF NOT EXISTS price_locks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL,
    event_id UUID NOT NULL,
    tier_id UUID NOT NULL,
    locked_price DECIMAL(10, 2) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_price_locks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_price_locks_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_price_locks_tier FOREIGN KEY (tier_id) REFERENCES ticket_tiers(id) ON DELETE CASCADE,
    CONSTRAINT chk_price_locks_quantity CHECK (quantity > 0 AND quantity <= 10)
);

CREATE INDEX idx_price_locks_user ON price_locks(user_id);
CREATE INDEX idx_price_locks_event_tier ON price_locks(event_id, tier_id);
CREATE INDEX idx_price_locks_expires ON price_locks(expires_at) WHERE used = FALSE;
CREATE UNIQUE INDEX idx_price_locks_active ON price_locks(user_id, event_id, tier_id) WHERE used = FALSE;
