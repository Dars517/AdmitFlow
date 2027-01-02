
package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;

import com.admitflow.application.AllocationApprovalService;
import com.admitflow.application.ApplicantAllocationResultService;
import com.admitflow.application.ApplicationService;
import com.admitflow.security.StaffPrincipal;

@SpringBootTest
@Transactional
class AllocationApprovalWorkflowTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private AllocationApprovalService approvalService;

    @Autowired
    private ApplicantAllocationResultService resultService;

    @Test
    void pendingResultsAreHiddenAndApprovedResultsBecomeVisible() {

        TestData data = createTestData();

        List<Map<String, Object>> pendingResults =
                resultService.getApprovedResults(
                        data.institutionId(),
                        data.applicationId());

        assertEquals(0, pendingResults.size());

        approvalService.approveAllocationRun(
                data.runId(),
                authenticatedStaff(
                        data.institutionId(),
                        "Academic Head"));

        List<Map<String, Object>> approvedResults =
                resultService.getApprovedResults(
                        data.institutionId(),
                        data.applicationId());

        assertEquals(1, approvedResults.size());
        assertEquals(
                "STAR-1",
                approvedResults.get(0).get("batch_name"));

        Map<String, Object> approval = jdbcTemplate.queryForMap(
                """
                SELECT approval_status,
                       approved_by_staff_id,
                       approved_by_staff_name,
                       approved_at
                FROM allocation_runs
                WHERE id = ?
                """,
                data.runId());

        assertEquals("APPROVED", approval.get("approval_status"));
        assertNotNull(approval.get("approved_by_staff_id"));
        assertEquals(
                "Academic Head",
                approval.get("approved_by_staff_name"));
        assertNotNull(approval.get("approved_at"));
    }

    @Test
    void staffWithoutApprovalAuthorityCannotApprove() {

        TestData data = createTestData();

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        createStaff(data.institutionId(), "Regular Staff"),
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_RUN")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }

    @Test
    void alreadyApprovedAllocationRunCannotBeApprovedAgain() {

        TestData data = createTestData();

        Authentication authentication = authenticatedStaff(
                data.institutionId(),
                "Academic Head");

        approvalService.approveAllocationRun(
                data.runId(),
                authentication);

        assertThrows(
                IllegalStateException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));
    }

    @Test
    void staffFromAnotherInstitutionCannotApproveAllocationRun() {

        TestData data = createTestData();

        UUID anotherInstitutionId = createInstitution(
                "Another Test Institution");

        Authentication authentication = authenticatedStaff(
                anotherInstitutionId,
                "Another Institution Head");

        assertThrows(
                IllegalStateException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void nullAuthenticationCannotApproveAllocationRun() {

        TestData data = createTestData();

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        null));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void unauthenticatedUserCannotApproveAllocationRun() {

        TestData data = createTestData();

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        createStaff(data.institutionId(), "Academic Head"),
                        null);

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void nonStaffPrincipalCannotApproveAllocationRun() {

        TestData data = createTestData();

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "ordinary-user",
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void staffWithNullStaffIdCannotApproveAllocationRun() {

        TestData data = createTestData();

        StaffPrincipal principal = createStaff(
                null,
                data.institutionId(),
                "Academic Head");

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void staffWithNullInstitutionIdCannotApproveAllocationRun() {

        TestData data = createTestData();

        StaffPrincipal principal = createStaff(
                UUID.randomUUID(),
                null,
                "Academic Head");

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    @Test
    void staffWithNullStaffNameCannotApproveAllocationRun() {

        TestData data = createTestData();

        StaffPrincipal principal = createStaff(
                UUID.randomUUID(),
                data.institutionId(),
                null);

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
    
    
    private Authentication authenticatedStaff(
            UUID institutionId,
            String staffName) {

        return new UsernamePasswordAuthenticationToken(
                createStaff(institutionId, staffName),
                null,
                List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));
    }

    private StaffPrincipal createStaff(
            UUID institutionId,
            String staffName) {

        return createStaff(
                UUID.randomUUID(),
                institutionId,
                staffName);
    }

    private StaffPrincipal createStaff(
            UUID staffId,
            UUID institutionId,
            String staffName) {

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

    private TestData createTestData() {

        UUID institutionId = createInstitution(
                "Approval Test Institution");

        UUID sessionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO academic_sessions (institution_id, name)
                VALUES (?, '2026-2027')
                RETURNING id
                """,
                UUID.class,
                institutionId);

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

        return new TestData(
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

    private record TestData(
            UUID institutionId,
            UUID applicationId,
            UUID runId) {
    }
    
    @Test
    void staffWithBlankStaffNameCannotApproveAllocationRun() {

        TestData data = createTestData();

        StaffPrincipal principal = createStaff(
                UUID.randomUUID(),
                data.institutionId(),
                "   ");

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalService.approveAllocationRun(
                        data.runId(),
                        authentication));

        String status = jdbcTemplate.queryForObject(
                "SELECT approval_status FROM allocation_runs WHERE id = ?",
                String.class,
                data.runId());

        assertEquals("PENDING", status);
    }
}