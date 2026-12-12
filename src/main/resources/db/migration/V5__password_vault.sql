-- Password vault sync. Everything here is encrypted on the phone before upload:
-- the server stores AES-GCM ciphertext and a password-wrapped vault key, and never
-- receives a plain password or any key that could decrypt one.

CREATE SEQUENCE vault_item_seq;

CREATE TABLE vault_item (
    id UUID PRIMARY KEY,                       -- chosen by the client
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    ciphertext TEXT NOT NULL,                  -- base64 AES-GCM output; empty for tombstones
    nonce VARCHAR(32) NOT NULL,                -- base64 12-byte GCM nonce; empty for tombstones
    key_version INTEGER NOT NULL,
    client_updated_at TIMESTAMPTZ NOT NULL,    -- last-write-wins clock, set by the client
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    seq BIGINT NOT NULL,                       -- change cursor for pulls
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_vault_item_user_seq ON vault_item(user_id, seq);

CREATE TABLE vault_key (
    user_id UUID PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE,
    wrapped_key TEXT NOT NULL,                 -- vault key, AES-GCM wrapped with a password-derived key
    nonce VARCHAR(32) NOT NULL,
    salt VARCHAR(64) NOT NULL,
    kdf VARCHAR(32) NOT NULL,
    iterations INTEGER NOT NULL,
    key_version INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
