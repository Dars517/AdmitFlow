
package com.admitflow.application;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.admitflow.security.StaffPrincipal;

@Service
public class AllocationApprovalService {

    private static final String APPROVAL_AUTHORITY =
            "ALLOTMENT_APPROVE";

    private final JdbcTemplate jdbcTemplate;

    public AllocationApprovalService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void approveAllocationRun(
            UUID allocationRunId,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                        instanceof StaffPrincipal staff)) {
            throw new AccessDeniedException(
                    "Authenticated staff access is required.");
        }

        boolean hasApprovalPermission =
                authentication.getAuthorities().stream()
                        .anyMatch(authority ->
                                APPROVAL_AUTHORITY.equals(
                                        authority.getAuthority()));

        if (!hasApprovalPermission) {
            throw new AccessDeniedException(
                    "You do not have permission to approve allocation runs.");
        }

        UUID staffId = staff.getStaffId();
        UUID institutionId = staff.getInstitutionId();
        String staffName = staff.getStaffName();

        if (staffId == null || institutionId == null
                || staffName == null || staffName.isBlank()) {
            throw new AccessDeniedException(
                    "Valid staff identity is required.");
        }

        int updatedRows = jdbcTemplate.update(
                """
                UPDATE allocation_runs
                SET approval_status = 'APPROVED',
                    approved_by_staff_id = ?,
                    approved_by_staff_name = ?,
                    approved_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                  AND institution_id = ?
                  AND approval_status = 'PENDING'
                """,
                staffId,
                staffName,
                allocationRunId,
                institutionId
        );

        if (updatedRows == 0) {
            throw new IllegalStateException(
                    "Allocation run was not found, or it has already been approved.");
        }
    }
}
