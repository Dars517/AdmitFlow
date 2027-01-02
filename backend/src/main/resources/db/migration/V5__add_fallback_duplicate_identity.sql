-- V5: Add fallback identity, application status,
-- and institution-level application constraints.

-- 1. Allow batch_allocations to reference applications
-- using institution-level composite foreign keys.
ALTER TABLE applications
ADD CONSTRAINT uq_applications_institution_id
UNIQUE (institution_id, id);


-- 2. Add application status.
ALTER TABLE applications
ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED';


-- 3. Add date of birth for fallback applicant identity.
-- parent_mobile already exists from V3.
ALTER TABLE applications
ADD COLUMN date_of_birth DATE;


-- 4. Normalize Indian mobile numbers:
-- 9876543210       -> 9876543210
-- +919876543210    -> 9876543210
-- 09876543210      -> 9876543210
ALTER TABLE applications
ADD COLUMN parent_mobile_normalized VARCHAR(10)
GENERATED ALWAYS AS (
    CASE
        WHEN parent_mobile IS NULL THEN NULL

        WHEN length(regexp_replace(parent_mobile, '[^0-9]', '', 'g')) = 10
        THEN regexp_replace(parent_mobile, '[^0-9]', '', 'g')

        WHEN length(regexp_replace(parent_mobile, '[^0-9]', '', 'g')) = 12
             AND left(regexp_replace(parent_mobile, '[^0-9]', '', 'g'), 2) = '91'
        THEN right(regexp_replace(parent_mobile, '[^0-9]', '', 'g'), 10)

        WHEN length(regexp_replace(parent_mobile, '[^0-9]', '', 'g')) = 11
             AND left(regexp_replace(parent_mobile, '[^0-9]', '', 'g'), 1) = '0'
        THEN right(regexp_replace(parent_mobile, '[^0-9]', '', 'g'), 10)

        ELSE NULL
    END
) STORED;


-- 5. Applicants without a student ID must provide
-- DOB and a valid normalized Indian mobile number.
ALTER TABLE applications
ADD CONSTRAINT ck_applications_fallback_identity
CHECK (
    student_id IS NOT NULL
    OR (
        date_of_birth IS NOT NULL
        AND parent_mobile_normalized IS NOT NULL
        AND parent_mobile_normalized ~ '^[6-9][0-9]{9}$'
    )
);


-- 6. Prevent duplicate fallback identities within
-- the same institution and academic session.
CREATE UNIQUE INDEX uq_applications_fallback_identity
ON applications (
    institution_id,
    academic_session_id,
    date_of_birth,
    parent_mobile_normalized
)
WHERE student_id IS NULL;


-- 7. Ensure batch allocations reference applications
-- belonging to the same institution.
ALTER TABLE batch_allocations
ADD CONSTRAINT fk_batch_allocations_application
FOREIGN KEY (institution_id, application_id)
REFERENCES applications(institution_id, id);
