-- A settlement is a real-world payment: payer pays payee `amount` to reduce what they owe.
-- Duplicate-submission protection lives HERE, in the database, not only in application code.

CREATE TABLE settlements (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id        UUID          NOT NULL REFERENCES expense_groups (id),
    payer_id        UUID          NOT NULL REFERENCES users (id),
    payee_id        UUID          NOT NULL REFERENCES users (id),
    amount          NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    currency        VARCHAR(3)    NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    idempotency_key UUID          NOT NULL,
    request_hash    VARCHAR(64)   NOT NULL,   -- detects the same key reused with a different body
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_settlements_distinct CHECK (payer_id <> payee_id),
    CONSTRAINT ux_settlements_payer_idempotency UNIQUE (payer_id, idempotency_key)
);

CREATE INDEX ix_settlements_group ON settlements (group_id, created_at DESC);
CREATE INDEX ix_settlements_payee ON settlements (payee_id);
