CREATE TABLE repair_request_submission_outbox (
    event_id UUID PRIMARY KEY,
    repair_request_id UUID NOT NULL UNIQUE
        REFERENCES repair_requests(id) ON DELETE CASCADE,
    event_payload JSONB NOT NULL,
    publish_attempts INTEGER NOT NULL DEFAULT 0 CHECK (publish_attempts >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ NULL,
    last_error_code VARCHAR(100) NULL
);

CREATE INDEX idx_repair_request_submission_outbox_due
    ON repair_request_submission_outbox (next_attempt_at, created_at)
    WHERE published_at IS NULL;