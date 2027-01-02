
package com.admitflow.application;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.admitflow.application.MeritRankingService.RankedApplicant;

@Service
public class BatchAllocationService {

    private static final int STAR_CAPACITY = 60;
    private static final int REGULAR_CAPACITY = 120;

    public record BatchAssignment(
            RankedApplicant applicant,
            String batchType,
            int batchNumber) {
    }

    public List<BatchAssignment> allocate(
            List<RankedApplicant> rankedApplicants) {

        if (rankedApplicants == null) {
            throw new IllegalArgumentException(
                    "Ranked applicant list cannot be null");
        }

        List<BatchAssignment> assignments = new ArrayList<>();

        for (int i = 0; i < rankedApplicants.size(); i++) {

            RankedApplicant applicant = rankedApplicants.get(i);

            if (applicant == null) {
                throw new IllegalArgumentException(
                        "Ranked applicant cannot be null");
            }

            if (i < STAR_CAPACITY) {
                assignments.add(new BatchAssignment(
                        applicant, "STAR", 1));
            } else {
                int regularPosition = i - STAR_CAPACITY;
                int regularBatchNumber =
                        (regularPosition / REGULAR_CAPACITY) + 1;

                assignments.add(new BatchAssignment(
                        applicant, "REGULAR", regularBatchNumber));
            }
        }

        return List.copyOf(assignments);
    }
}
