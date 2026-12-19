-- Payments the Android app imports from a bank statement (CSV). The statement file itself is
-- never sent: only each payment's details and the user's own edits are stored.
ALTER TABLE finance_transaction ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE finance_transaction ADD CONSTRAINT ck_finance_transaction_source
    CHECK (source IN ('MANUAL', 'CSV_IMPORT', 'SMS'));
ALTER TABLE finance_transaction ADD COLUMN import_key VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN custom_title VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN hidden_from_totals BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE finance_transaction ADD COLUMN bank_name VARCHAR(80);
ALTER TABLE finance_transaction ADD COLUMN account_last4 VARCHAR(4);
ALTER TABLE finance_transaction ADD COLUMN payee VARCHAR(160);
ALTER TABLE finance_transaction ADD COLUMN vpa VARCHAR(128);
ALTER TABLE finance_transaction ADD COLUMN reference_number VARCHAR(64);
ALTER TABLE finance_transaction ADD COLUMN narration VARCHAR(512);

-- One live copy of each statement line per user, however often or wherever it is imported.
CREATE UNIQUE INDEX uq_finance_transaction_import_key
    ON finance_transaction(user_id, import_key)
    WHERE deleted_at IS NULL AND import_key IS NOT NULL;
