
package com.admitflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

import com.admitflow.application.ApplicationService;
import com.admitflow.application.ApplicantAllocationResultService;
import com.admitflow.controller.ApplicationController;
import com.admitflow.exception.GlobalExceptionHandler;

@SpringBootTest
@Transactional
class ApplicationControllerHttpTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private ApplicantAllocationResultService resultService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new ApplicationController(
                                applicationService,
                                resultService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void institutionCanAccessItsOwnApplication() throws Exception {

        UUID institutionA = createInstitution("Institution A");
        UUID sessionId = createSession(institutionA);

        UUID applicationId = applicationService.submitApplication(
                institutionA,
                sessionId,
                null,
                LocalDate.of(2005, 1, 1),
                "9876543210");

        mockMvc.perform(
                get("/api/applications/{applicationId}", applicationId)
                        .requestAttr("institutionId", institutionA))
                .andExpect(status().isOk());
    }

    @Test
    void anotherInstitutionReceives404() throws Exception {

        UUID institutionA = createInstitution("Institution A");
        UUID institutionB = createInstitution("Institution B");

        UUID sessionId = createSession(institutionA);

        UUID applicationId = applicationService.submitApplication(
                institutionA,
                sessionId,
                null,
                LocalDate.of(2005, 1, 1),
                "9876543210");

        mockMvc.perform(
                get("/api/applications/{applicationId}", applicationId)
                        .requestAttr("institutionId", institutionB))
                .andExpect(status().isNotFound());
    }

    @Test
    void applicantCannotSeePendingAllocationResults() throws Exception {

        AllocationTestData data = createAllocationTestData();

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        data.applicationId())
                        .requestAttr("institutionId", data.institutionId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void applicantCanSeeResultsAfterApproval() throws Exception {

        AllocationTestData data = createAllocationTestData();

        jdbcTemplate.update(
                """
                UPDATE allocation_runs
                SET approval_status = 'APPROVED',
                    approved_by_staff_id = ?,
                    approved_by_staff_name = ?,
                    approved_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                UUID.randomUUID(),
                "Academic Head",
                data.runId());

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        data.applicationId())
                        .requestAttr("institutionId", data.institutionId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].batch_name").value("STAR-1"));
    }

    @Test
    void applicantCannotSeeCancelledAllocationResults() throws Exception {

        AllocationTestData data = createAllocationTestData();

        jdbcTemplate.update(
                """
                UPDATE allocation_runs
                SET approval_status = 'APPROVED',
                    approved_by_staff_id = ?,
                    approved_by_staff_name = ?,
                    approved_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                UUID.randomUUID(),
                "Academic Head",
                data.runId());

        jdbcTemplate.update(
                """
                UPDATE batch_allocations
                SET allocation_status = 'CANCELLED'
                WHERE allocation_run_id = ?
                """,
                data.runId());

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        data.applicationId())
                        .requestAttr("institutionId", data.institutionId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void applicantCannotSeeTransferredAllocationResults() throws Exception {

        AllocationTestData data = createAllocationTestData();

        jdbcTemplate.update(
                """
                UPDATE allocation_runs
                SET approval_status = 'APPROVED',
                    approved_by_staff_id = ?,
                    approved_by_staff_name = ?,
                    approved_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                UUID.randomUUID(),
                "Academic Head",
                data.runId());

        jdbcTemplate.update(
                """
                UPDATE batch_allocations
                SET allocation_status = 'TRANSFERRED'
                WHERE allocation_run_id = ?
                """,
                data.runId());

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        data.applicationId())
                        .requestAttr("institutionId", data.institutionId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void anotherInstitutionCannotSeeAllocationResults() throws Exception {

        AllocationTestData data = createAllocationTestData();

        UUID anotherInstitution = createInstitution(
                "Another Institution");

        jdbcTemplate.update(
                """
                UPDATE allocation_runs
                SET approval_status = 'APPROVED',
                    approved_by_staff_id = ?,
                    approved_by_staff_name = ?,
                    approved_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                UUID.randomUUID(),
                "Academic Head",
                data.runId());

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        data.applicationId())
                        .requestAttr("institutionId", anotherInstitution))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returns404WhenApplicationDoesNotExist() throws Exception {

        UUID institutionId = createInstitution("Test Institution");

        mockMvc.perform(
                get("/api/applications/{applicationId}", UUID.randomUUID())
                        .requestAttr("institutionId", institutionId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void returns400WhenApplicationIdIsInvalid() throws Exception {

        UUID institutionId = createInstitution("Test Institution");

        mockMvc.perform(
                get("/api/applications/{applicationId}", "invalid-uuid")
                        .requestAttr("institutionId", institutionId))
                .andExpect(status().isBadRequest());
    }

    private AllocationTestData createAllocationTestData() {

        UUID institutionId = createInstitution("Results Test Institution");

        UUID sessionId = createSession(institutionId);

        UUID centreId = jdbcTemplate.queryForObject(
                """
                INSERT INTO centres
                    (institution_id, name, location)
                VALUES (?, 'Main Centre', 'Vijayawada')
                RETURNING id
                """,
                UUID.class,
                institutionId);

        UUID courseOfferingId = jdbcTemplate.queryForObject(
                """
                INSERT INTO course_offerings
                    (institution_id, course_name, course_code, centre_id)
                VALUES (?, 'Java Full Stack', ?, ?)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                "JAVA-" + UUID.randomUUID(),
                centreId);

        UUID applicationId = applicationService.submitApplication(
                institutionId,
                sessionId,
                null,
                LocalDate.of(2005, 1, 1),
                "9876543210");

        UUID batchId = jdbcTemplate.queryForObject(
                """
                INSERT INTO batches
                    (institution_id, course_offering_id,
                     batch_name, batch_type, capacity)
                VALUES (?, ?, 'STAR-1', 'STAR', 60)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                courseOfferingId);

        UUID runId = jdbcTemplate.queryForObject(
                """
                INSERT INTO allocation_runs
                    (institution_id, academic_session_id,
                     course_offering_id)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                sessionId,
                courseOfferingId);

        jdbcTemplate.update(
                """
                INSERT INTO batch_allocations
                    (institution_id, batch_id, application_id,
                     merit_score, allocation_run_id)
                VALUES (?, ?, ?, 95.00, ?)
                """,
                institutionId,
                batchId,
                applicationId,
                runId);

        return new AllocationTestData(
                institutionId,
                applicationId,
                runId);
    }

    private UUID createInstitution(String name) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO institutions (name) VALUES (?) RETURNING id",
                UUID.class,
                name);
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
                "2026-2027");
    }

    @Test
    void returns400WhenInstitutionIdIsMissing() throws Exception {

        mockMvc.perform(
                get("/api/applications/{applicationId}", UUID.randomUUID()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns400WhenInstitutionIdIsMissingForAllocationResults() throws Exception {

        mockMvc.perform(
                get("/api/applications/{applicationId}/results",
                        UUID.randomUUID()))
                .andExpect(status().isBadRequest());
    }

    private record AllocationTestData(
            UUID institutionId,
            UUID applicationId,
            UUID runId) {
    }
}
