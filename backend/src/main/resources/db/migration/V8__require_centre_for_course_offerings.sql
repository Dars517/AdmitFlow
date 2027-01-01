-- V8: Require every course offering to belong to a centre.

ALTER TABLE course_offerings
    ALTER COLUMN centre_id SET NOT NULL;