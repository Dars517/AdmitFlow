package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.admitflow.application.AllocationApprovalService;
import com.admitflow.application.ApplicantAllocationResultService;
import com.admitflow.application.ApplicationService;
import com.admitflow.controller.ApplicationController;
import com.admitflow.exception.ApplicationNotFoundException;
import com.admitflow.exception.DuplicateApplicationException;
import com.admitflow.exception.GlobalExceptionHandler;
import com.admitflow.security.StaffPrincipal;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * Verifies that personal data exercised through currently implemented backend
 * workflows (mobile number, date of birth, applicant name stored in DB, and
 * staff approver name) is not exposed in application logs during both
 * successful and unsuccessful operations.
 *
 * Scope limitation documented explicitly: email address, password login, and
 * JWT token workflows are NOT yet implemented in the repository (V1-V8 migrations
 * and services). Those fields cannot be exercised end-to-end until those
 * features are added by the team.
 */
@SpringBootTest
class PersonalDataLoggingTest extends PostgresTestcontainerBase {

    private static final String FICTIONAL_APPLICANT_NAME = "Aarav FictionalTester";
    private static final String FICTIONAL_MOBILE = "9123456789";
    private static final String FICTIONAL_MOBILE_ALT_FORMAT = "+91 91234-56789";
    private static final LocalDate FICTIONAL_DOB = LocalDate.of(2006, 4, 15);
    private static final String FICTIONAL_STAFF_NAME = "Synthetic HeadVerifier";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private AllocationApprovalService approvalService;

    @Autowired
    private ApplicantAllocationResultService resultService;

    private ListAppender<ILoggingEvent> logAppender;
    private Logger rootLogger;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        logAppender = new ListAppender<>();
        logAppender.start();
        rootLogger.addAppender(logAppender);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new ApplicationController(applicationService, resultService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        if (rootLogger != null && logAppender != null) {
            rootLogger.detachAppender(logAppender);
            logAppender.stop();
        }
    }

    @Test
    void applicationSubmissionRetrievalAndErrorsDoNotLogPersonalData() throws Exception {
        UUID institutionId = createInstitution("Privacy Test Institution");
        try {
            UUID sessionId = createSession(institutionId);

            // 1. Successful submission with fictional DOB and mobile
            UUID applicationId = applicationService.submitApplication(
                    institutionId,
                    sessionId,
                    null,
                    FICTIONAL_DOB,
                    FICTIONAL_MOBILE);

            // Populate fictional applicant_name column (nullable DB column from V3)
            jdbcTemplate.update(
                    "UPDATE applications SET applicant_name = ? WHERE id = ?",
                    FICTIONAL_APPLICANT_NAME,
                    applicationId);

            // 2. Successful retrieval (service + HTTP)
            Map<String, Object> fetched = applicationService.getApplication(institutionId, applicationId);
            assertEquals(applicationId, fetched.get("id"));
            assertFalse(fetched.containsKey("parent_mobile"), "API map should not expose parent_mobile");
            assertFalse(fetched.containsKey("date_of_birth"), "API map should not expose date_of_birth");
            assertFalse(fetched.containsKey("applicant_name"), "API map should not expose applicant_name");

            mockMvc.perform(
                    get("/api/applications/{applicationId}", applicationId)
                            .requestAttr("institutionId", institutionId))
                    .andExpect(status().isOk());

            // 3. Duplicate submission error (different phone format)
            assertThrows(
                    DuplicateApplicationException.class,
                    () -> applicationService.submitApplication(
                            institutionId,
                            sessionId,
                            null,
                            FICTIONAL_DOB,
                            FICTIONAL_MOBILE_ALT_FORMAT));

            // 4. Not found error (service + HTTP)
            UUID missingId = UUID.randomUUID();
            assertThrows(
                    ApplicationNotFoundException.class,
                    () -> applicationService.getApplication(institutionId, missingId));

            mockMvc.perform(
                    get("/api/applications/{applicationId}", missingId)
                            .requestAttr("institutionId", institutionId))
                    .andExpect(status().isNotFound());

            // 5. Constraint violation on missing fallback identity
            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> applicationService.submitApplication(
                            institutionId,
                            sessionId,
                            null,
                            null,
                            null));

            assertNoPersonalDataInLogs(
                    FICTIONAL_APPLICANT_NAME,
                    FICTIONAL_MOBILE,
                    FICTIONAL_MOBILE_ALT_FORMAT,
                    FICTIONAL_DOB.toString());
        } finally {
            cleanupInstitutionData(institutionId);
        }
    }

    @Test
    void allocationApprovalSuccessAndRejectionDoNotLogPersonalData() {
        UUID institutionId = createInstitution("Approval Privacy Institution");
        try {
            UUID sessionId = createSession(institutionId);

            UUID centreId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO centres (institution_id, name, location)
                    VALUES (?, 'Privacy Centre', 'Synthetic City')
                    RETURNING id
                    """,
                    UUID.class,
                    institutionId);

            UUID courseOfferingId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO course_offerings
                        (institution_id, course_name, course_code, centre_id)
                    VALUES (?, 'Privacy Course', ?, ?)
                    RETURNING id
                    """,
                    UUID.class,
                    institutionId,
                    "PC-" + UUID.randomUUID(),
                    centreId);

            UUID runId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO allocation_runs
                        (institution_id, academic_session_id, course_offering_id)
                    VALUES (?, ?, ?)
                    RETURNING id
                    """,
                    UUID.class,
                    institutionId,
                    sessionId,
                    courseOfferingId);

            // Unauthorized attempt with fictional staff name
            Authentication unauthorized = new UsernamePasswordAuthenticationToken(
                    staffPrincipal(UUID.randomUUID(), institutionId, FICTIONAL_STAFF_NAME),
                    null,
                    List.of(new SimpleGrantedAuthority("ALLOTMENT_RUN")));

            assertThrows(
                    AccessDeniedException.class,
                    () -> approvalService.approveAllocationRun(runId, unauthorized));

            // Authorized approval with fictional staff name
            Authentication authorized = new UsernamePasswordAuthenticationToken(
                    staffPrincipal(UUID.randomUUID(), institutionId, FICTIONAL_STAFF_NAME),
                    null,
                    List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

            approvalService.approveAllocationRun(runId, authorized);

            // Duplicate approval rejection
            assertThrows(
                    IllegalStateException.class,
                    () -> approvalService.approveAllocationRun(runId, authorized));

            assertNoPersonalDataInLogs(FICTIONAL_STAFF_NAME);
        } finally {
            cleanupInstitutionData(institutionId);
        }
    }

    private void cleanupInstitutionData(UUID institutionId) {
        jdbcTemplate.update("DELETE FROM batch_allocations WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM allocation_runs WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM batches WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM applications WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM course_offerings WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM centres WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM academic_sessions WHERE institution_id = ?", institutionId);
        jdbcTemplate.update("DELETE FROM institutions WHERE id = ?", institutionId);
    }

    private void assertNoPersonalDataInLogs(String... sensitiveValues) {
        StringBuilder captured = new StringBuilder();
        for (ILoggingEvent event : logAppender.list) {
            captured.append(event.getFormattedMessage()).append('\n');
            if (event.getThrowableProxy() != null && event.getThrowableProxy().getMessage() != null) {
                captured.append(event.getThrowableProxy().getMessage()).append('\n');
            }
        }

        String allLogs = captured.toString();
        for (String value : sensitiveValues) {
            assertFalse(
                    allLogs.contains(value),
                    "Captured logs unexpectedly contained sensitive/personal value: " + value);
        }
    }

    private StaffPrincipal staffPrincipal(UUID staffId, UUID institutionId, String staffName) {
        return new StaffPrincipal() {
            @Override
            public UUID getStaffId() {
                return staffId;
            }

            @Override
            public UUID getInstitutionId() {
                return institutionId;
            }

            @Override
            public String getStaffName() {
                return staffName;
            }
        };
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
                VALUES (?, '2026-2027')
                RETURNING id
                """,
                UUID.class,
                institutionId);
    }
}
