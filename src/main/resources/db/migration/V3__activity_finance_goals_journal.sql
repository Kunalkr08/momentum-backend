CREATE TABLE daily_activity (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    date_key DATE NOT NULL,
    total_steps BIGINT NOT NULL CHECK (total_steps >= 0),
    distance_meters DOUBLE PRECISION NOT NULL CHECK (distance_meters >= 0),
    estimated_calories DOUBLE PRECISION NOT NULL CHECK (estimated_calories >= 0),
    active_minutes INTEGER NOT NULL CHECK (active_minutes >= 0),
    step_goal INTEGER NOT NULL CHECK (step_goal > 0),
    data_source VARCHAR(24) NOT NULL,
    last_synced_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_daily_activity_user_date UNIQUE (user_id, date_key)
);
CREATE INDEX ix_daily_activity_user_date ON daily_activity(user_id, date_key DESC);

CREATE TABLE activity_hourly (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    date_key DATE NOT NULL,
    hour_start TIMESTAMPTZ NOT NULL,
    steps BIGINT NOT NULL CHECK (steps >= 0),
    CONSTRAINT uq_activity_hourly_user_date_hour UNIQUE (user_id, date_key, hour_start)
);
CREATE INDEX ix_activity_hourly_user_date ON activity_hourly(user_id, date_key);

CREATE TABLE activity_settings (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE REFERENCES app_user(id) ON DELETE CASCADE,
    daily_step_goal INTEGER NOT NULL CHECK (daily_step_goal > 0),
    preferred_data_source VARCHAR(24) NOT NULL,
    automatic_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE finance_category (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    icon_name VARCHAR(80) NOT NULL,
    color_hex VARCHAR(9) NOT NULL,
    sort_order INTEGER NOT NULL,
    transaction_type VARCHAR(16) NOT NULL,
    is_custom BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uq_finance_category_name_type
    ON finance_category(user_id, LOWER(name), transaction_type) WHERE deleted_at IS NULL;

CREATE TABLE finance_transaction (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    amount_inr NUMERIC(19, 2) NOT NULL CHECK (amount_inr >= 0),
    type VARCHAR(16) NOT NULL,
    category_id UUID REFERENCES finance_category(id) ON DELETE SET NULL,
    merchant VARCHAR(160) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    payment_method VARCHAR(64) NOT NULL,
    is_recurring BOOLEAN NOT NULL,
    note TEXT NOT NULL,
    currency_code VARCHAR(3) NOT NULL DEFAULT 'INR',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_finance_transaction_user_time ON finance_transaction(user_id, occurred_at DESC);
CREATE INDEX ix_finance_transaction_user_type_time ON finance_transaction(user_id, type, occurred_at DESC);

CREATE TABLE finance_budget (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES finance_category(id) ON DELETE CASCADE,
    month_key VARCHAR(7) NOT NULL,
    limit_inr NUMERIC(19, 2) NOT NULL CHECK (limit_inr >= 0),
    warning_percent INTEGER NOT NULL CHECK (warning_percent BETWEEN 1 AND 100),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_finance_budget_category_month UNIQUE (user_id, category_id, month_key)
);
CREATE INDEX ix_finance_budget_user_month ON finance_budget(user_id, month_key);

CREATE TABLE goal (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    start_date DATE NOT NULL,
    target_date DATE,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_goal_user_status_date ON goal(user_id, status, target_date);

CREATE TABLE goal_habit (
    goal_id UUID NOT NULL REFERENCES goal(id) ON DELETE CASCADE,
    habit_id UUID NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    PRIMARY KEY (goal_id, habit_id)
);
CREATE INDEX ix_goal_habit_habit ON goal_habit(habit_id);

CREATE TABLE goal_milestone (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    goal_id UUID NOT NULL REFERENCES goal(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    target_value DOUBLE PRECISION,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_goal_milestone_user_goal ON goal_milestone(user_id, goal_id);

CREATE TABLE daily_journal (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    date_key DATE NOT NULL,
    mood INTEGER CHECK (mood BETWEEN 1 AND 5),
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_daily_journal_user_date UNIQUE (user_id, date_key)
);
CREATE INDEX ix_daily_journal_user_date ON daily_journal(user_id, date_key DESC);
