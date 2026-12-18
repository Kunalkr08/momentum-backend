-- Payments the Android app reads from bank SMS. The raw message text is never sent;
-- only the parsed payment details and the user's own edits are stored.
ALTER TABLE finance_transaction ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE finance_transaction ADD CONSTRAINT ck_finance_transaction_source CHECK (source IN ('MANUAL', 'SMS'));
ALTER TABLE finance_transaction ADD COLUMN sms_dedupe_key VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN custom_title VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN hidden_from_totals BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE finance_transaction ADD COLUMN bank_name VARCHAR(80);
ALTER TABLE finance_transaction ADD COLUMN account_last4 VARCHAR(4);
ALTER TABLE finance_transaction ADD COLUMN counterparty VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN reference_number VARCHAR(64);
ALTER TABLE finance_transaction ADD COLUMN sms_sender VARCHAR(32);

-- One live copy of each bank SMS per user, however many devices import it.
CREATE UNIQUE INDEX uq_finance_transaction_sms_key
    ON finance_transaction(user_id, sms_dedupe_key)
    WHERE deleted_at IS NULL AND sms_dedupe_key IS NOT NULL;
