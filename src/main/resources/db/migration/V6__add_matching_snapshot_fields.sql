-- R3.4: Persist authoritative matching inputs with the repair request.
-- Product category is copied from Product Service after ownership verification.
ALTER TABLE repair_requests
    ADD COLUMN product_category_id UUID,
    ADD COLUMN service_city VARCHAR(100),
    ADD COLUMN service_state VARCHAR(100),
    ADD COLUMN service_postal_code VARCHAR(20),
    ADD COLUMN service_country VARCHAR(2),
    ADD COLUMN assessment_id UUID,
    ADD COLUMN fault_category VARCHAR(100);

CREATE TABLE repair_request_required_skills (
    repair_request_id UUID NOT NULL,
    skill_order INTEGER NOT NULL,
    skill_name VARCHAR(100) NOT NULL,
    CONSTRAINT pk_repair_request_required_skills
        PRIMARY KEY (repair_request_id, skill_order),
    CONSTRAINT fk_repair_request_required_skills_request
        FOREIGN KEY (repair_request_id) REFERENCES repair_requests(id) ON DELETE CASCADE,
    CONSTRAINT ck_repair_request_required_skill_non_blank
        CHECK (length(btrim(skill_name)) > 0)
);
