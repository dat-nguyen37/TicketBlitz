-- =============================================================================
-- TicketBlitz Order & Payment Service Schema (PostgreSQL 16)
-- Enforces AGENT.md Section 2.3 Composite/Unique Indexes & Optimistic Locking
-- =============================================================================

CREATE TABLE IF NOT EXISTS users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    phone         VARCHAR(30),
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email
    ON users (email);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
    id               UUID PRIMARY KEY,
    order_code       VARCHAR(40)    NOT NULL,
    user_id          UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    event_id         UUID           NOT NULL,
    event_name       VARCHAR(200)   NOT NULL,
    event_venue      VARCHAR(200)   NOT NULL,
    event_start_time TIMESTAMPTZ,
    status           VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    payment_method   VARCHAR(30)    NOT NULL,
    total_amount     NUMERIC(15, 2) NOT NULL,
    expires_at       TIMESTAMPTZ,
    paid_at          TIMESTAMPTZ,
    version          BIGINT         NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_orders_code
    ON orders (order_code);

CREATE INDEX IF NOT EXISTS idx_orders_user_created
    ON orders (user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_orders_status_created
    ON orders (status, created_at DESC);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
    id         UUID PRIMARY KEY,
    order_id   UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    seat_code  VARCHAR(20)    NOT NULL,
    tier_name  VARCHAR(50)    NOT NULL,
    unit_price NUMERIC(15, 2) NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_order_items_order_id
    ON order_items (order_id);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
    id               UUID PRIMARY KEY,
    order_id         UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    user_id          UUID           NOT NULL,
    payment_method   VARCHAR(30)    NOT NULL,
    amount           NUMERIC(15, 2) NOT NULL,
    status           VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    idempotency_key  VARCHAR(120)   NOT NULL,
    external_tx_id   VARCHAR(120),
    qr_url           VARCHAR(600),
    transfer_content VARCHAR(120),
    paid_at          TIMESTAMPTZ,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_payments_idempotency
    ON payments (idempotency_key);

CREATE INDEX IF NOT EXISTS idx_payments_order_id
    ON payments (order_id);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS wallets (
    id         UUID PRIMARY KEY,
    user_id    UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    balance    NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    currency   VARCHAR(10)    NOT NULL DEFAULT 'VND',
    version    BIGINT         NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_wallets_user_id
    ON wallets (user_id);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS wallet_transactions (
    id              UUID PRIMARY KEY,
    wallet_id       UUID           NOT NULL REFERENCES wallets (id) ON DELETE CASCADE,
    type            VARCHAR(30)    NOT NULL,
    amount          NUMERIC(15, 2) NOT NULL,
    balance_before  NUMERIC(15, 2) NOT NULL,
    balance_after   NUMERIC(15, 2) NOT NULL,
    reference_id    VARCHAR(100),
    description     VARCHAR(300)   NOT NULL,
    idempotency_key VARCHAR(120)   NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_wallet_tx_idempotency
    ON wallet_transactions (idempotency_key);

CREATE INDEX IF NOT EXISTS idx_wallet_tx_wallet_created
    ON wallet_transactions (wallet_id, created_at DESC);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS withdrawal_requests (
    id                  UUID PRIMARY KEY,
    user_id             UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    wallet_id           UUID           NOT NULL REFERENCES wallets (id) ON DELETE RESTRICT,
    amount              NUMERIC(15, 2) NOT NULL,
    bank_name           VARCHAR(100)   NOT NULL,
    bank_account_number VARCHAR(50)    NOT NULL,
    bank_account_name   VARCHAR(150)   NOT NULL,
    status              VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    admin_note          VARCHAR(300),
    reviewed_by         UUID,
    reviewed_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_withdraw_status_created
    ON withdrawal_requests (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_withdraw_user_created
    ON withdrawal_requests (user_id, created_at DESC);

-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS processed_events (
    id           UUID PRIMARY KEY,
    event_id     VARCHAR(100) NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_processed_event_id
    ON processed_events (event_id);
