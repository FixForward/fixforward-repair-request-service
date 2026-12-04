-- K4.7: Store Document Service UUID references for repair request attachments.
-- Document IDs are external references; no cross-service foreign key is created.

CREATE TABLE repair_request_attachments (
    repair_request_id UUID NOT NULL,
    attachment_order INTEGER NOT NULL,
    document_id UUID NOT NULL,

    CONSTRAINT pk_repair_request_attachments
        PRIMARY KEY (repair_request_id, attachment_order),

    CONSTRAINT uk_repair_request_attachment_document
        UNIQUE (repair_request_id, document_id),

    CONSTRAINT ck_repair_request_attachment_order
        CHECK (attachment_order >= 0),

    CONSTRAINT fk_repair_request_attachments_repair_request
        FOREIGN KEY (repair_request_id)
        REFERENCES repair_requests (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_repair_request_attachments_document_id
    ON repair_request_attachments (document_id);