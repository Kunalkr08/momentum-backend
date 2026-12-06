CREATE TABLE sync_change (
    sequence_id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    entity_type VARCHAR(32) NOT NULL,
    entity_id UUID NOT NULL,
    operation VARCHAR(12) NOT NULL,
    entity_version BIGINT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    payload JSONB NOT NULL
);
CREATE INDEX ix_sync_change_user_cursor ON sync_change(user_id, sequence_id);
CREATE INDEX ix_sync_change_entity_version
    ON sync_change(user_id, entity_type, entity_id, sequence_id DESC);

CREATE TABLE sync_mutation_receipt (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    mutation_id UUID NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(12) NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id UUID NOT NULL,
    server_version BIGINT,
    code VARCHAR(64),
    message VARCHAR(500),
    processed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_sync_mutation_user_id UNIQUE (user_id, mutation_id)
);
CREATE INDEX ix_sync_mutation_processed_at ON sync_mutation_receipt(user_id, processed_at DESC);
