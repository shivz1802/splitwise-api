-- Expenses and how they are split.
-- All FKs are RESTRICT (the default): financial history must never vanish through a cascade.
-- Expenses are soft-deleted (deleted_at), never physically deleted.

CREATE TABLE expenses (
    id           UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id     UUID          NOT NULL REFERENCES expense_groups (id),
    paid_by      UUID          NOT NULL REFERENCES users (id),
    description  VARCHAR(255)  NOT NULL,
    amount       NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    currency     VARCHAR(3)    NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    split_type   VARCHAR(10)   NOT NULL CHECK (split_type IN ('EQUAL', 'EXACT', 'PERCENT')),
    expense_date DATE          NOT NULL,
    created_by   UUID          NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    deleted_at   TIMESTAMPTZ,
    version      BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX ix_expenses_group_date ON expenses (group_id, expense_date DESC);
CREATE INDEX ix_expenses_paid_by    ON expenses (paid_by);

-- The computed owed amount is ALWAYS stored, whatever the split type was.
-- Never recompute from percentages at read time: a rounding-rule change would rewrite history.
CREATE TABLE expense_splits (
    id          UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id  UUID          NOT NULL REFERENCES expenses (id),
    user_id     UUID          NOT NULL REFERENCES users (id),
    amount_owed NUMERIC(19,2) NOT NULL CHECK (amount_owed >= 0),
    percentage  NUMERIC(5,2)  CHECK (percentage BETWEEN 0 AND 100),
    CONSTRAINT ux_expense_splits_expense_user UNIQUE (expense_id, user_id)
);

CREATE INDEX ix_expense_splits_user ON expense_splits (user_id);

-- Invariant SUM(expense_splits.amount_owed) = expenses.amount cannot be a CHECK (it spans rows).
-- It is enforced in SplitCalculator and covered by tests.
