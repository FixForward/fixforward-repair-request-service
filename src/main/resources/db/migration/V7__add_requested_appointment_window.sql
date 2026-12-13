-- R3.9: preserve the customer-selected appointment window for availability matching.
ALTER TABLE repair_requests
    ADD COLUMN requested_appointment_start TIMESTAMPTZ,
    ADD COLUMN requested_appointment_end TIMESTAMPTZ;

ALTER TABLE repair_requests
    ADD CONSTRAINT ck_repair_request_appointment_window
        CHECK ((requested_appointment_start IS NULL AND requested_appointment_end IS NULL)
            OR (requested_appointment_start IS NOT NULL AND requested_appointment_end IS NOT NULL
                AND requested_appointment_end > requested_appointment_start));
