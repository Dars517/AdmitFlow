-- Academic sessions belong to an institution.
CREATE TABLE academic_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_academic_sessions_institution
        FOREIGN KEY (institution_id) REFERENCES institutions(id),

    CONSTRAINT uq_academic_sessions_institution_id
        UNIQUE (institution_id, id)
);

-- Minimal student identity records.
CREATE TABLE students (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_students_institution
        FOREIGN KEY (institution_id) REFERENCES institutions(id),

    CONSTRAINT uq_students_institution_id
        UNIQUE (institution_id, id)
);

-- Applications can initially exist without a linked student.
CREATE TABLE applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL,
    academic_session_id UUID NOT NULL,
    student_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_applications_academic_session
        FOREIGN KEY (institution_id, academic_session_id)
        REFERENCES academic_sessions(institution_id, id),

    CONSTRAINT fk_applications_student
        FOREIGN KEY (institution_id, student_id)
        REFERENCES students(institution_id, id)
);

-- Prevent multiple applications for the same student
-- within the same institution and academic session.
CREATE UNIQUE INDEX uq_applications_student_session
ON applications (institution_id, academic_session_id, student_id)
WHERE student_id IS NOT NULL;
