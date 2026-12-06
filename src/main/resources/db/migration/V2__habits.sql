  CREATE TABLE habit_category (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    icon_name VARCHAR(80) NOT NULL,
    color_hex VARCHAR(9) NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uq_habit_category_user_name
    ON habit_category (user_id, LOWER(name)) WHERE deleted_at IS NULL;

CREATE TABLE habit (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    category_id UUID REFERENCES habit_category(id) ON DELETE SET NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    icon_name VARCHAR(80) NOT NULL,
    color_hex VARCHAR(9) NOT NULL,
    tracking_type VARCHAR(24) NOT NULL,
    target_value DOUBLE PRECISION NOT NULL,
    target_unit VARCHAR(32) NOT NULL,
    frequency VARCHAR(16) NOT NULL,
    schedule_days_mask INTEGER NOT NULL,
    target_count_per_week INTEGER NOT NULL,
    rest_days_mask INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL,
    time_zone_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_habit_user_status ON habit(user_id, status) WHERE deleted_at IS NULL;
CREATE INDEX ix_habit_category ON habit(category_id);

CREATE TABLE habit_log (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    habit_id UUID NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    date_key DATE NOT NULL,
    value DOUBLE PRECISION NOT NULL,
    target_value_snapshot DOUBLE PRECISION NOT NULL,
    unit_snapshot VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    start_time_minutes INTEGER,
    end_time_minutes INTEGER,
    note TEXT,
    recorded_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_habit_log_user_habit_date UNIQUE (user_id, habit_id, date_key)
);
CREATE INDEX ix_habit_log_user_date ON habit_log(user_id, date_key);
CREATE INDEX ix_habit_log_habit_status ON habit_log(habit_id, status);

CREATE TABLE habit_reminder (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    habit_id UUID NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    time_minutes INTEGER NOT NULL,
    days_of_week_mask INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_habit_reminder_time CHECK (time_minutes BETWEEN 0 AND 1439)
);
CREATE INDEX ix_habit_reminder_habit ON habit_reminder(user_id, habit_id, enabled);
