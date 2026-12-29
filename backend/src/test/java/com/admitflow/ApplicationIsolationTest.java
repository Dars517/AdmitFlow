
package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import java.util.UUID;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.admitflow.application.ApplicationService;
import com.admitflow.exception.ApplicationNotFoundException;

@SpringBootTest
@Transactional
class ApplicationIsolationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationService applicationService;

    @Test
    void institutionCanAccessItsOwnApplication() {

        UUID institutionA = createInstitution("Institution A");
        UUID sessionId = createSession(institutionA);

        UUID applicationId = applicationService.submitApplication(
                institutionA,
                sessionId,
                null,
                LocalDate.of(2008, 5, 12),
                "9876543210");

        Map<String, Object> result =
                applicationService.getApplication(institutionA, applicationId);

        assertEquals(applicationId, result.get("id"));
        assertEquals(institutionA, result.get("institution_id"));
    }

    @Test
    void institutionCannotAccessAnotherInstitutionsApplication() {

        UUID institutionA = createInstitution("Institution A");
        UUID institutionB = createInstitution("Institution B");

        UUID sessionId = createSession(institutionA);

        UUID applicationId = applicationService.submitApplication(
                institutionA,
                sessionId,
                null,
                LocalDate.of(2008, 5, 12),
                "9876543210");

        assertThrows(
                ApplicationNotFoundException.class,
                () -> applicationService.getApplication(
                        institutionB, applicationId)
        );
    }

    private UUID createInstitution(String name) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO institutions (name) VALUES (?) RETURNING id",
                UUID.class,
                name
        );
    }

    private UUID createSession(UUID institutionId) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO academic_sessions (institution_id, name)
                VALUES (?, ?)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                "2026-2027"
        );
    }
}
