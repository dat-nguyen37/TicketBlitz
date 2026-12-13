-- =============================================================================
-- TicketBlitz Ticket Service Schema (PostgreSQL 16)
-- Enforces AGENT.md Section 2.3 Composite/Unique Indexes & Optimistic Locking
-- =============================================================================

CREATE TABLE IF NOT EXISTS events (
    id              UUID PRIMARY KEY,
    title           VARCHAR(200)   NOT NULL,
    slug            VARCHAR(220)   NOT NULL,
    description     TEXT           NOT NULL,
    category        VARCHAR(50)    NOT NULL,
    status          VARCHAR(30)    NOT NULL,
    venue           VARCHAR(200)   NOT NULL,
    city            VARCHAR(100)   NOT NULL,
    banner_url      VARCHAR(500)   NOT NULL,
    organizer       VARCHAR(150)   NOT NULL,
    start_time      TIMESTAMPTZ    NOT NULL,
    end_time        TIMESTAMPTZ    NOT NULL,
    min_price       NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    total_seats     INT            NOT NULL DEFAULT 0,
    available_seats INT            NOT NULL DEFAULT 0,
    version         BIGINT         NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_events_slug
    ON events (slug);

CREATE INDEX IF NOT EXISTS idx_events_status_start_time
    ON events (status, start_time);

CREATE INDEX IF NOT EXISTS idx_events_category_status
    ON events (category, status);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS seat_tiers (
    id          UUID PRIMARY KEY,
    event_id    UUID           NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    name        VARCHAR(50)    NOT NULL,
    price       NUMERIC(15, 2) NOT NULL,
    color_hex   VARCHAR(20)    NOT NULL DEFAULT '#8B5CF6',
    sort_order  INT            NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_seat_tiers_event_name
    ON seat_tiers (event_id, name);

CREATE INDEX IF NOT EXISTS idx_seat_tiers_event_id
    ON seat_tiers (event_id);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS seats (
    id              UUID PRIMARY KEY,
    event_id        UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    seat_tier_id    UUID        NOT NULL REFERENCES seat_tiers (id) ON DELETE RESTRICT,
    seat_code       VARCHAR(20) NOT NULL,
    row_label       VARCHAR(10) NOT NULL,
    seat_number     INT         NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    sold_to_user_id UUID        NULL,
    version         BIGINT      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_seats_event_code
    ON seats (event_id, seat_code);

CREATE INDEX IF NOT EXISTS idx_seats_event_status
    ON seats (event_id, status);

CREATE INDEX IF NOT EXISTS idx_seats_seat_tier_id
    ON seats (seat_tier_id);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS processed_events (
    id           UUID PRIMARY KEY,
    event_id     VARCHAR(100) NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_processed_event_id
    ON processed_events (event_id);
