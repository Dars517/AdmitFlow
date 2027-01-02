package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.admitflow.application.AllocationApprovalService;
import com.admitflow.application.ApplicationService;
import com.admitflow.security.StaffPrincipal;

/**
 * Integration test verifying that concurrent approval attempts on the same
 * pending allocation run allow exactly one approval and reject the second
 * request cleanly without deadlocks, timeouts, or duplicate allocations.
 *
 * Intentionally NOT annotated with @Transactional so fixture rows are committed
 * before worker threads execute independent transactions and connections.
 */
@SpringBootTest
class ConcurrentAllocationApprovalTest extends PostgresTestcontainerBase {

    private static final int CONCURRENCY_ITERATIONS = 10;
    private static final long TIMEOUT_SECONDS = 15;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private AllocationApprovalService approvalService;

    @Test
    void concurrentApprovalAllowsOnlyOneSuccessAndRejectsSecondCleanly() throws Exception {
        for (int iteration = 1; iteration <= CONCURRENCY_ITERATIONS; iteration++) {
            TestFixture fixture = createCommittedFixture(iteration);

            try {
                ApproverIdentity approverA = new ApproverIdentity(
                        UUID.randomUUID(),
                        fixture.institutionId(),
                        "Synthetic Approver A");
                ApproverIdentity approverB = new ApproverIdentity(
                        UUID.randomUUID(),
                        fixture.institutionId(),
                        "Synthetic Approver B");

                Authentication authA = buildApprovalAuth(approverA);
                Authentication authB = buildApprovalAuth(approverB);

                ExecutorService executor = Executors.newFixedThreadPool(2);
                CountDownLatch readyLatch = new CountDownLatch(2);
                CountDownLatch startLatch = new CountDownLatch(1);

                try {
                    Future<ApprovalOutcome> futureA = executor.submit(() ->
                            invokeApproval(fixture.runId(), authA, approverA, readyLatch, startLatch));
                    Future<ApprovalOutcome> futureB = executor.submit(() ->
                            invokeApproval(fixture.runId(), authB, approverB, readyLatch, startLatch));

                    assertTrue(
                            readyLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                            "Iteration " + iteration + ": worker threads did not become ready in time");

                    startLatch.countDown();

                    ApprovalOutcome outcomeA = futureA.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    ApprovalOutcome outcomeB = futureB.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

                    List<ApprovalOutcome> outcomes = List.of(outcomeA, outcomeB);
                    List<ApprovalOutcome> successes = outcomes.stream()
                            .filter(ApprovalOutcome::succeeded)
                            .toList();
                    List<ApprovalOutcome> failures = outcomes.stream()
                            .filter(outcome -> !outcome.succeeded())
                            .toList();

                    assertEquals(
                            1,
                            successes.size(),
                            "Iteration " + iteration + ": expected exactly 1 successful approval, got " + outcomes);
                    assertEquals(
                            1,
                            failures.size(),
                            "Iteration " + iteration + ": expected exactly 1 rejected approval, got " + outcomes);

                    Throwable rejection = failures.get(0).error();
                    assertTrue(
                            rejection instanceof IllegalStateException,
                            "Iteration " + iteration + ": expected IllegalStateException, got " + rejection);
                    assertTrue(
                            rejection.getMessage() != null
                                    && rejection.getMessage().toLowerCase().contains("already been approved"),
                            "Iteration " + iteration + ": unexpected rejection message: " + rejection.getMessage());

                    ApproverIdentity winner = successes.get(0).approver();

                    Map<String, Object> runRow = jdbcTemplate.queryForMap(
                            """
                            SELECT approval_status,
                                   approved_by_staff_id,
                                   approved_by_staff_name,
                                   approved_at
                            FROM allocation_runs
                            WHERE id = ?
                            """,
                            fixture.runId());

                    assertEquals("APPROVED", runRow.get("approval_status"));
                    assertEquals(winner.staffId(), runRow.get("approved_by_staff_id"));
                    assertEquals(winner.staffName(), runRow.get("approved_by_staff_name"));
                    assertNotNull(runRow.get("approved_at"));

                    Integer allocationCount = jdbcTemplate.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM batch_allocations
                            WHERE institution_id = ?
                              AND allocation_run_id = ?
                            """,
                            Integer.class,
                            fixture.institutionId(),
                            fixture.runId());

                    assertEquals(1, allocationCount, "Iteration " + iteration + ": duplicate allotment results detected");
                } finally {
                    executor.shutdownNow();
                    assertTrue(
                            executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                            "Iteration " + iteration + ": executor did not terminate cleanly");
                }
            } finally {
                cleanupFixture(fixture);
            }
        }
    }

    @Test
    void concurrentApprovalWithMultipleRunsMaintainsStrictIsolation() throws Exception {
        List<TestFixture> fixtures = new ArrayList<>();
        try {
            TestFixture first = createCommittedFixture(101);
            TestFixture second = createCommittedFixture(102);
            fixtures.add(first);
            fixtures.add(second);

            ApproverIdentity approverFirst = new ApproverIdentity(
                    UUID.randomUUID(), first.institutionId(), "Synthetic Approver 1");
            ApproverIdentity approverSecond = new ApproverIdentity(
                    UUID.randomUUID(), second.institutionId(), "Synthetic Approver 2");

            ExecutorService executor = Executors.newFixedThreadPool(2);
            CountDownLatch readyLatch = new CountDownLatch(2);
            CountDownLatch startLatch = new CountDownLatch(1);
            try {
                Future<ApprovalOutcome> f1 = executor.submit(() ->
                        invokeApproval(first.runId(), buildApprovalAuth(approverFirst), approverFirst, readyLatch, startLatch));
                Future<ApprovalOutcome> f2 = executor.submit(() ->
                        invokeApproval(second.runId(), buildApprovalAuth(approverSecond), approverSecond, readyLatch, startLatch));

                assertTrue(readyLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
                startLatch.countDown();

                assertTrue(f1.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).succeeded());
                assertTrue(f2.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).succeeded());
            } finally {
                executor.shutdownNow();
                executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } finally {
            for (TestFixture fixture : fixtures) {
                cleanupFixture(fixture);
            }
        }
    }

    private ApprovalOutcome invokeApproval(
            UUID runId,
            Authentication authentication,
            ApproverIdentity approver,
            CountDownLatch readyLatch,
            CountDownLatch startLatch) {
        readyLatch.countDown();
        try {
            if (!startLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return ApprovalOutcome.failure(approver, new IllegalStateException("Timed out waiting to start"));
            }
            approvalService.approveAllocationRun(runId, authentication);
            return ApprovalOutcome.success(approver);
        } catch (Throwable throwable) {
            return ApprovalOutcome.failure(approver, throwable);
        }
    }

    private Authentication buildApprovalAuth(ApproverIdentity identity) {
        StaffPrincipal principal = new StaffPrincipal() {
            @Override
            public UUID getStaffId() {
                return identity.staffId();
            }

            @Override
            public UUID getInstitutionId() {
                return identity.institutionId();
            }

            @Override
            public String getStaffName() {
                return identity.staffName();
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ALLOTMENT_APPROVE")));
    }

    private TestFixture createCommittedFixture(int iteration) {
        UUID institutionId = jdbcTemplate.queryForObject(
                "INSERT INTO institutions (name) VALUES (?) RETURNING id",
                UUID.class,
                "Concurrency Test Institution " + iteration + " " + UUID.randomUUID());

        UUID sessionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO academic_sessions (institution_id, name)
                VALUES (?, ?)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                "2026-2027");

        UUID centreId = jdbcTemplate.queryForObject(
                """
                INSERT INTO centres (institution_id, name, location)
                VALUES (?, 'Test Centre', 'Synthetic City')
                RETURNING id
                """,
                UUID.class,
                institutionId);

        UUID courseOfferingId = jdbcTemplate.queryForObject(
                """
                INSERT INTO course_offerings
                    (institution_id, course_name, course_code, centre_id)
                VALUES (?, 'Test Course', ?, ?)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                "TC-" + UUID.randomUUID(),
                centreId);

        UUID applicationId = applicationService.submitApplication(
                institutionId,
                sessionId,
                null,
                LocalDate.of(2006, 1, Math.min(28, (iteration % 28) + 1)),
                "910000" + String.format("%04d", iteration % 10000));

        UUID batchId = jdbcTemplate.queryForObject(
                """
                INSERT INTO batches
                    (institution_id, course_offering_id, batch_name, batch_type, capacity)
                VALUES (?, ?, 'STAR-1', 'STAR', 60)
                RETURNING id
                """,
                UUID.class,
                institutionId,
                courseOfferingId);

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

        jdbcTemplate.update(
                """
                INSERT INTO batch_allocations
                    (institution_id, batch_id, application_id, merit_score, allocation_run_id)
                VALUES (?, ?, ?, 92.50, ?)
                """,
                institutionId,
                batchId,
                applicationId,
                runId);

        return new TestFixture(
                institutionId,
                sessionId,
                centreId,
                courseOfferingId,
                applicationId,
                batchId,
                runId);
    }

    private void cleanupFixture(TestFixture fixture) {
        jdbcTemplate.update(
                "DELETE FROM batch_allocations WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM allocation_runs WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM batches WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM applications WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM course_offerings WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM centres WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM academic_sessions WHERE institution_id = ?",
                fixture.institutionId());
        jdbcTemplate.update(
                "DELETE FROM institutions WHERE id = ?",
                fixture.institutionId());
    }

    private record ApproverIdentity(
            UUID staffId,
            UUID institutionId,
            String staffName) {
    }

    private record ApprovalOutcome(
            ApproverIdentity approver,
            boolean succeeded,
            Throwable error) {

        static ApprovalOutcome success(ApproverIdentity approver) {
            return new ApprovalOutcome(approver, true, null);
        }

        static ApprovalOutcome failure(ApproverIdentity approver, Throwable error) {
            return new ApprovalOutcome(approver, false, error);
        }
    }

    private record TestFixture(
            UUID institutionId,
            UUID sessionId,
            UUID centreId,
            UUID courseOfferingId,
            UUID applicationId,
            UUID batchId,
            UUID runId) {
    }
}
