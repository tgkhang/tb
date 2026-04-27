CREATE TABLE IF NOT EXISTS account_requests (
    session_id      UUID        PRIMARY KEY,
    correlation_id  UUID        NOT NULL,
    customer_id     UUID        NOT NULL,
    status          VARCHAR(50) NOT NULL,
    account_number  VARCHAR(50),
    failure_reason  VARCHAR(500),
    attempt_count   INT         NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
