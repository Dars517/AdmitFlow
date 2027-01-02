
-- 1. Create course offerings
CREATE TABLE course_offerings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    institution_id UUID NOT NULL,
    course_name VARCHAR(150) NOT NULL,
    course_code VARCHAR(50) NOT NULL,
    description TEXT,
    duration VARCHAR(50),

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_course_offerings_institution
        FOREIGN KEY (institution_id)
        REFERENCES institutions(id),

    CONSTRAINT uq_course_offerings_institution_code
        UNIQUE (institution_id, course_code),

    CONSTRAINT uq_course_offerings_institution_id
        UNIQUE (institution_id, id)
);

CREATE INDEX idx_course_offerings_institution_id
    ON course_offerings(institution_id);


-- 2. Add applicant form fields to existing applications table
ALTER TABLE applications
    ADD COLUMN applicant_name VARCHAR(150),
    ADD COLUMN parent_mobile VARCHAR(20),
    ADD COLUMN course_of_interest VARCHAR(150),
    ADD COLUMN enquiry_source VARCHAR(100);


-- 3. Create application documents table
CREATE TABLE application_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    application_id UUID NOT NULL,

    original_file_name VARCHAR(255) NOT NULL,
    stored_file_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(500) NOT NULL,

    content_type VARCHAR(100),
    file_size_bytes BIGINT NOT NULL,

    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),

    rejection_reason TEXT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_document_application
        FOREIGN KEY (application_id)
        REFERENCES applications(id),

    CONSTRAINT chk_document_rejection_reason
        CHECK (
            (verification_status = 'REJECTED'
                AND rejection_reason IS NOT NULL
                AND TRIM(rejection_reason) <> '')
            OR
            (verification_status <> 'REJECTED'
                AND rejection_reason IS NULL)
        )
);

CREATE INDEX idx_application_documents_application_id
    ON application_documents(application_id);
