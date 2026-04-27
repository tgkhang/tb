CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE onboarding_sessions (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    correlation_id   UUID        NOT NULL,
    idempotency_key  VARCHAR(255) UNIQUE,
    status           VARCHAR(50) NOT NULL,
    customer_id      UUID,
    account_number   VARCHAR(50),
    first_name       VARCHAR(100),
    last_name        VARCHAR(100),
    date_of_birth    VARCHAR(20),
    email            VARCHAR(255),
    phone            VARCHAR(50),
    document_refs    JSONB,
    failure_reason   VARCHAR(500),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version          BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_sessions_status    ON onboarding_sessions (status);
CREATE INDEX idx_sessions_customer  ON onboarding_sessions (customer_id);

CREATE TABLE session_state_history (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id     UUID        NOT NULL REFERENCES onboarding_sessions(id),
    previous_state VARCHAR(50),
    new_state      VARCHAR(50) NOT NULL,
    changed_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reason         VARCHAR(500)
);

CREATE INDEX idx_history_session ON session_state_history (session_id);
