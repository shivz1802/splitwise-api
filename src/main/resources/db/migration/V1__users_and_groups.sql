-- Users, groups, memberships.
-- Conventions: UUID PKs, TIMESTAMPTZ everywhere, NUMERIC for money, explicit constraints,
-- explicit indexes on FK columns (Postgres does NOT create them automatically).

CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(254) NOT NULL,
    display_name  VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       BIGINT       NOT NULL DEFAULT 0
);

-- Case-insensitive uniqueness. The app also lower-cases emails before saving.
CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));

-- NOTE: named expense_groups because GROUPS is a Postgres keyword.
CREATE TABLE expense_groups (
    id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(100) NOT NULL,
    currency   VARCHAR(3)   NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    created_by UUID         NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX ix_expense_groups_created_by ON expense_groups (created_by);

-- Members are never deleted: leaving sets left_at. Old expenses still reference them.
CREATE TABLE group_members (
    group_id  UUID        NOT NULL REFERENCES expense_groups (id),
    user_id   UUID        NOT NULL REFERENCES users (id),
    role      VARCHAR(10) NOT NULL CHECK (role IN ('OWNER', 'MEMBER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at   TIMESTAMPTZ,
    PRIMARY KEY (group_id, user_id)
);

-- PK covers lookups by group; this covers "which groups is this user in?"
CREATE INDEX ix_group_members_user ON group_members (user_id);
