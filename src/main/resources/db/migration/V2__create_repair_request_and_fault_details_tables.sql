-- K4.3: Create RepairRequest and FaultDetails persistence tables.
-- Customer and product IDs are external service references, not foreign keys.

CREATE TABLE repair_requests (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    product_id UUID NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX idx_repair_requests_customer_id
    ON repair_requests (customer_id);

CREATE INDEX idx_repair_requests_product_id
    ON repair_requests (product_id);

CREATE TABLE fault_details (
    id UUID PRIMARY KEY,
    repair_request_id UUID NOT NULL,
    fault_description TEXT NOT NULL,
    error_code VARCHAR(100),
    additional_information TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,

    CONSTRAINT uk_fault_details_repair_request_id
        UNIQUE (repair_request_id),

    CONSTRAINT ck_fault_details_description_non_blank
        CHECK (length(btrim(fault_description)) > 0),

    CONSTRAINT fk_fault_details_repair_request
        FOREIGN KEY (repair_request_id)
        REFERENCES repair_requests (id)
        ON DELETE CASCADE
);