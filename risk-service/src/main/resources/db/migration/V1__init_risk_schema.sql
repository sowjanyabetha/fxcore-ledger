CREATE SCHEMA IF NOT EXISTS risk;
SET SEARCH_PATH TO risk, public;

CREATE TABLE risk.risk_assessments(
    id UUID PRIMARY KEY,
    transfer_id UUID NOT NULL UNIQUE,
    from_account_id UUID NOT NULL,
    to_account_id UUID NOT NULL,
    amount BIGINT NOT NULL CHECK ( amount > 0 ),
    currency CHAR(3) NOT NULL,
    decision VARCHAR(20) NOT NULL
        CHECK (decision IN (
                            'APPROVED',
                            'REJECTED',
                            'FLAGGED'
            )),
    reason_code VARCHAR(50) NOT NULL,
    reason TEXT,
    occurred_at TIMESTAMPTZ NOT NULL,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);


CREATE TABLE risk.transaction_activity(
    id UUID PRIMARY KEY,
    transfer_id UUID NOT NULL UNIQUE,
    from_account_id UUID NOT NULL,
    to_account_id UUID NOT NULL,
    amount BIGINT NOT NULL CHECK (amount > 0),
    currency CHAR(3) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transaction_activity_account_time
    ON risk.transaction_activity(
            from_account_id,
            occurred_at
        );