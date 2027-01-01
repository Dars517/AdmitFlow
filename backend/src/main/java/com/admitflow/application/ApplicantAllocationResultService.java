
package com.admitflow.application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicantAllocationResultService {

    private final JdbcTemplate jdbcTemplate;

    public ApplicantAllocationResultService(
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getApprovedResults(
            UUID institutionId,
            UUID applicationId) {

        return jdbcTemplate.queryForList(
                """
                SELECT
                    ba.id AS allocation_id,
                    b.batch_name,
                    b.batch_type,
                    ba.merit_score,
                    ba.allocated_at
                FROM batch_allocations ba
                JOIN allocation_runs ar
                    ON ar.institution_id = ba.institution_id
                   AND ar.id = ba.allocation_run_id
                JOIN batches b
                    ON b.institution_id = ba.institution_id
                   AND b.id = ba.batch_id
                WHERE ba.institution_id = ?
                  AND ba.application_id = ?
                  AND ar.approval_status = 'APPROVED'
                  AND ba.allocation_status = 'ACTIVE'
                ORDER BY ba.allocated_at, ba.id
                """,
                institutionId,
                applicationId
        );
    }
}
