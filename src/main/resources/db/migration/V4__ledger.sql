-- Immutable, double-entry style audit trail.
-- Balance of a user in a group = SUM(amount) of their rows.
-- Entries sharing a (source_type, source_id) always sum to 0.
-- Corrections are NEW reversing rows; existing rows are never changed.

CREATE TABLE ledger_entries (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id    UUID          NOT NULL REFERENCES expense_groups (id),
    user_id     UUID          NOT NULL REFERENCES users (id),
    amount      NUMERIC(19,2) NOT NULL,          -- signed: + is owed to the user, - is owed by the user
    currency    VARCHAR(3)    NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    source_type VARCHAR(12)   NOT NULL CHECK (source_type IN ('EXPENSE', 'SETTLEMENT', 'REVERSAL')),
    source_id   UUID          NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_ledger_group_user ON ledger_entries (group_id, user_id);
CREATE INDEX ix_ledger_source     ON ledger_entries (source_type, source_id);

CREATE FUNCTION ledger_entries_append_only() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'ledger_entries is append-only (% not allowed)', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_ledger_entries_no_update_delete
    BEFORE UPDATE OR DELETE ON ledger_entries
    FOR EACH ROW EXECUTE FUNCTION ledger_entries_append_only();

CREATE TRIGGER trg_ledger_entries_no_truncate
    BEFORE TRUNCATE ON ledger_entries
    FOR EACH STATEMENT EXECUTE FUNCTION ledger_entries_append_only();
