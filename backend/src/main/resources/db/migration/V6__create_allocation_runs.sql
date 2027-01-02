
-- V6: Create allocation runs and run-level approval workflow.

CREATE TABLE allocation_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    institution_id UUID NOT NULL,
    academic_session_id UUID NOT NULL,
    course_offering_id UUID NOT NULL,

    approval_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (approval_status IN ('PENDING', 'APPROVED')),

    approved_by_staff_id UUID,
    approved_by_staff_name VARCHAR(150),
    approved_at TIMESTAMP,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_allocation_runs_institution_id
        UNIQUE (institution_id, id),

    CONSTRAINT fk_allocation_runs_institution
        FOREIGN KEY (institution_id)
        REFERENCES institutions(id),

    CONSTRAINT fk_allocation_runs_academic_session
        FOREIGN KEY (institution_id, academic_session_id)
        REFERENCES academic_sessions(institution_id, id),

    CONSTRAINT fk_allocation_runs_course_offering
        FOREIGN KEY (institution_id, course_offering_id)
        REFERENCES course_offerings(institution_id, id),

    CONSTRAINT chk_allocation_runs_approval
        CHECK (
            (
                approval_status = 'PENDING'
                AND approved_by_staff_id IS NULL
                AND approved_by_staff_name IS NULL
                AND approved_at IS NULL
            )
            OR
            (
                approval_status = 'APPROVED'
                AND approved_by_staff_id IS NOT NULL
                AND approved_by_staff_name IS NOT NULL
                AND approved_at IS NOT NULL
            )
        )
);

CREATE INDEX idx_allocation_runs_institution
    ON allocation_runs(institution_id);

CREATE INDEX idx_allocation_runs_status
    ON allocation_runs(institution_id, approval_status);


-- Link batch allocations to their allocation run.
ALTER TABLE batch_allocations
    ADD COLUMN allocation_run_id UUID;

ALTER TABLE batch_allocations
    ADD CONSTRAINT fk_batch_allocations_allocation_run
    FOREIGN KEY (institution_id, allocation_run_id)
    REFERENCES allocation_runs(institution_id, id);

CREATE INDEX idx_batch_allocations_run
    ON batch_allocations(institution_id, allocation_run_id);
