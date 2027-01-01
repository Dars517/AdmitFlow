
-- V7: Create institution centres and associate course offerings.

CREATE TABLE centres (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    institution_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    location VARCHAR(255) NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_centres_institution_id
        UNIQUE (institution_id, id),

    CONSTRAINT fk_centres_institution
        FOREIGN KEY (institution_id)
        REFERENCES institutions(id)
);

CREATE INDEX idx_centres_institution_id
    ON centres(institution_id);

-- Initially nullable to support existing course offerings
-- in environments that may already contain data.
ALTER TABLE course_offerings
    ADD COLUMN centre_id UUID;

-- Ensure a course offering can only reference a centre
-- belonging to the same institution.
ALTER TABLE course_offerings
    ADD CONSTRAINT fk_course_offerings_centre
    FOREIGN KEY (institution_id, centre_id)
    REFERENCES centres(institution_id, id);

CREATE INDEX idx_course_offerings_centre
    ON course_offerings(institution_id, centre_id);
