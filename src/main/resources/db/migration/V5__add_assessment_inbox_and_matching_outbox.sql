-- Persist incoming AI event ids and readiness events in the same database transactions
-- as the request state change. RabbitMQ delivery is at-least-once.
CREATE TABLE repair_request_event_inbox (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE repair_request_event_outbox (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    event_type VARCHAR(100) NOT NULL,
    routing_key VARCHAR(180) NOT NULL,
    repair_request_id UUID NOT NULL,
    event_payload JSONB NOT NULL,
    publish_attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    last_error_code VARCHAR(100),
    CONSTRAINT fk_repair_request_event_outbox_request
        FOREIGN KEY (repair_request_id) REFERENCES repair_requests(id) ON DELETE CASCADE,
    CONSTRAINT uk_repair_request_ready_event
        UNIQUE (event_type, repair_request_id),
    CONSTRAINT ck_repair_request_outbox_publish_attempts
        CHECK (publish_attempts >= 0)
);

CREATE INDEX idx_repair_request_event_outbox_due
    ON repair_request_event_outbox (next_attempt_at, created_at)
    WHERE published_at IS NULL;