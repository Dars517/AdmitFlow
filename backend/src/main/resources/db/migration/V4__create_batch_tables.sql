
-- V4: Batch management tables for AdmitFlow

CREATE TABLE batches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL,
    course_offering_id UUID NOT NULL,
    batch_name VARCHAR(100) NOT NULL,
    batch_type VARCHAR(20) NOT NULL
        CHECK (batch_type IN ('STAR', 'REGULAR')),
    capacity INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_batch_capacity
        CHECK (capacity > 0),

    CONSTRAINT uq_batches_institution_id
        UNIQUE (institution_id, id),

    CONSTRAINT fk_batches_institution
        FOREIGN KEY (institution_id)
        REFERENCES institutions(id)
);

CREATE TABLE batch_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL,
    batch_id UUID NOT NULL,
    application_id UUID NOT NULL,
    merit_score NUMERIC(5,2),
    allocation_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (allocation_status IN ('ACTIVE', 'TRANSFERRED', 'CANCELLED')),
    allocated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_batch_allocations_institution_id
        UNIQUE (institution_id, id),

    CONSTRAINT fk_batch_allocations_institution
        FOREIGN KEY (institution_id)
        REFERENCES institutions(id),

    CONSTRAINT fk_batch_allocations_batch
        FOREIGN KEY (institution_id, batch_id)
        REFERENCES batches(institution_id, id)
);
