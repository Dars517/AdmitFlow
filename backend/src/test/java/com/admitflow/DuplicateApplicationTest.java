package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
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

    private static final LocalDate DOB =
            LocalDate.of(2008, 5, 12);

    private static final String MOBILE =
            "9876543210";

    private static final String DUPLICATE_MESSAGE =
            "A student can submit only one application per academic session.";

    @Test
    void shouldRejectDuplicateStudentApplication() {

        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");
        UUID studentId = createStudent(institutionId);

        applicationService.submitApplication(
                institutionId, sessionId, studentId, null, null);

        DuplicateApplicationException exception = assertThrows(
                DuplicateApplicationException.class,
                () -> applicationService.submitApplication(
                        institutionId, sessionId, studentId, null, null));

        assertEquals(DUPLICATE_MESSAGE, exception.getMessage());
    }

    @Test
    void shouldAllowSameStudentInDifferentSessions() {

        UUID institutionId = createInstitution();
        UUID firstSession = createSession(institutionId, "2026-2027");
        UUID secondSession = createSession(institutionId, "2027-2028");
        UUID studentId = createStudent(institutionId);

        applicationService.submitApplication(
                institutionId, firstSession, studentId, null, null);

        applicationService.submitApplication(
                institutionId, secondSession, studentId, null, null);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applications WHERE student_id = ?",
                Integer.class, studentId);

        assertEquals(2, count);
    }

    @Test
    void shouldRejectDuplicateFallbackIdentityWithDifferentMobileFormats() {

        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");

        applicationService.submitApplication(
                institutionId, sessionId, null,
                DOB, "+91 98765-43210");

        DuplicateApplicationException exception = assertThrows(
                DuplicateApplicationException.class,
                () -> applicationService.submitApplication(
                        institutionId, sessionId, null,
                        DOB, "9876543210"));

        assertEquals(DUPLICATE_MESSAGE, exception.getMessage());
    }

    @Test
    void shouldAllowDifferentMobileNumbersInSameSession() {

        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");

        applicationService.submitApplication(
                institutionId, sessionId, null, DOB, "9876543210");

        applicationService.submitApplication(
                institutionId, sessionId, null, DOB, "9876543211");

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM applications
                WHERE academic_session_id = ?
                AND student_id IS NULL
                """,
                Integer.class, sessionId);

        assertEquals(2, count);
    }

    @Test
    void shouldAllowSameFallbackIdentityInDifferentSessions() {

        UUID institutionId = createInstitution();
        UUID firstSession = createSession(institutionId, "2026-2027");
        UUID secondSession = createSession(institutionId, "2027-2028");

        applicationService.submitApplication(
                institutionId, firstSession, null, DOB, MOBILE);

        applicationService.submitApplication(
                institutionId, secondSession, null, DOB, MOBILE);

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM applications
                WHERE student_id IS NULL
                """,
                Integer.class);

        assertEquals(2, count);
    }

    @Test
    void shouldRejectFallbackApplicationWithoutIdentityDetails() {

        UUID institutionId = createInstitution();
        UUID sessionId = createSession(institutionId, "2026-2027");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> applicationService.submitApplication(
                        institutionId, sessionId, null, null, null));
    }

    private UUID createInstitution() {
        return jdbcTemplate.queryForObject(
                "INSERT INTO institutions (name) VALUES (?) RETURNING id",
                UUID.class, "Test Institution");
    }

    private UUID createSession(UUID institutionId, String name) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO academic_sessions (institution_id, name)
                VALUES (?, ?)
                RETURNING id
                """,
                UUID.class, institutionId, name);
    }

    private UUID createStudent(UUID institutionId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO students (institution_id) VALUES (?) RETURNING id",
                UUID.class, institutionId);
    }
}