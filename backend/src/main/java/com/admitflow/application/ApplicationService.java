

package com.admitflow.application;
import com.admitflow.exception.DuplicateApplicationException;
import com.admitflow.exception.ApplicationNotFoundException;

import java.util.Map;
import java.util.UUID;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.admitflow.exception.DuplicateApplicationException;

@Service
public class ApplicationService {

    private static final String DUPLICATE_INDEX =
            "uq_applications_student_session";

    private final JdbcTemplate jdbcTemplate;

    public ApplicationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public UUID submitApplication(
            UUID institutionId,
            UUID academicSessionId,
            UUID studentId) {

        try {
            return jdbcTemplate.queryForObject(
                    """
                    INSERT INTO applications
                    (institution_id, academic_session_id, student_id)
                    VALUES (?, ?, ?)
                    RETURNING id
                    """,
                    UUID.class,
                    institutionId,
                    academicSessionId,
                    studentId
            );

        } catch (DataIntegrityViolationException exception) {

            Throwable cause = exception.getMostSpecificCause();

            if (cause instanceof PSQLException postgresException
                    && postgresException.getServerErrorMessage() != null
                    && DUPLICATE_INDEX.equals(
                            postgresException.getServerErrorMessage().getConstraint())) {

                throw new DuplicateApplicationException(
                        "A student can submit only one application per academic session."
                );
            }

            throw exception;
        }
    }

    public Map<String, Object> getApplication(
            UUID institutionId,
            UUID applicationId) {

        try {
            return jdbcTemplate.queryForMap(
                    """
                    SELECT id, institution_id, academic_session_id,
                           student_id, created_at, updated_at
                    FROM applications
                    WHERE id = ?
                      AND institution_id = ?
                    """,
                    applicationId,
                    institutionId
            );

        } catch (EmptyResultDataAccessException exception) {
            throw new ApplicationNotFoundException(
                    "Application not found"
            );
        }
    }
}
