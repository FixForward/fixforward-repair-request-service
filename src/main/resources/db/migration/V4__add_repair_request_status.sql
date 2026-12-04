-- K4.10: Persist the repair request lifecycle status.
ALTER TABLE repair_requests
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'PENDING';

ALTER TABLE repair_requests
    ADD CONSTRAINT ck_repair_requests_status
        CHECK (status IN (
            'PENDING',
            'RETRYING',
            'READY_FOR_MATCHING',
            'MATCHED',
            'FAILED',
            'CANCELLED'
        ));