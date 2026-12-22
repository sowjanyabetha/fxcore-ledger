ALTER TABLE  ledger.outbox_events

    ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0,

    ADD COLUMN next_retry_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    ADD COLUMN last_error TEXT,

    ADD CONSTRAINT chk_outbox_retry_count
        CHECK (retry_count >= 0);


DROP INDEX ledger.idx_outbox_events_pending;

CREATE INDEX idx_outbox_events_pending
ON ledger.outbox_events (next_retry_at, created_at)
WHERE status = 'PENDING';