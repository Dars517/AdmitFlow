package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.admitflow.application.ApplicationService;
import com.admitflow.exception.DuplicateApplicationException;

@SpringBootTest
@Transactional
class DuplicateApplicationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ApplicationService applicationService;

    @Test
    void shouldRejectDuplicateApplicationForSameStudentAndSession() {
        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");
        UUID studentId = createStudent(institutionId);

        insertApplication(institutionId, sessionId, studentId);

        assertThrows(DataIntegrityViolationException.class,
                () -> insertApplication(institutionId, sessionId, studentId));
    }

    @Test
    void shouldAllowSameStudentInDifferentSessions() {
        UUID institutionId = createInstitution();
        UUID firstSession = createSession(institutionId, "2026-2027");
        UUID secondSession = createSession(institutionId, "2027-2028");
        UUID studentId = createStudent(institutionId);

        insertApplication(institutionId, firstSession, studentId);
        insertApplication(institutionId, secondSession, studentId);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applications WHERE student_id = ?",
                Integer.class, studentId);

        assertEquals(2, count);
    }

    @Test
    void shouldAllowApplicationWithoutStudentId() {
        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");

        insertApplication(institutionId, sessionId, null);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applications WHERE academic_session_id = ?",
                Integer.class, sessionId);

        assertEquals(1, count);
    }

    private UUID createInstitution() {
        return jdbcTemplate.queryForObject(
                "INSERT INTO institutions (name) VALUES (?) RETURNING id",
                UUID.class, "Test Institution");
    }

    private UUID createSession(UUID institutionId, String name) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO academic_sessions (institution_id, name) VALUES (?, ?) RETURNING id",
                UUID.class, institutionId, name);
    }

    private UUID createStudent(UUID institutionId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO students (institution_id) VALUES (?) RETURNING id",
                UUID.class, institutionId);
    }

    private void insertApplication(
            UUID institutionId, UUID sessionId, UUID studentId) {

        jdbcTemplate.update(
                "INSERT INTO applications (institution_id, academic_session_id, student_id) VALUES (?, ?, ?)",
                institutionId, sessionId, studentId);
    }
    @Test
    void shouldReturnClearMessageForDuplicateApplication() {

        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");
        UUID studentId = createStudent(institutionId);

        applicationService.submitApplication(
                institutionId, sessionId, studentId);

        DuplicateApplicationException exception = assertThrows(
                DuplicateApplicationException.class,
                () -> applicationService.submitApplication(
                        institutionId, sessionId, studentId));

        assertEquals(
                "A student can submit only one application per academic session.",
                exception.getMessage());
    }
}
