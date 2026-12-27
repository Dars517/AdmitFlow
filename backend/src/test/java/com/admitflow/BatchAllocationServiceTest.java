package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.admitflow.application.BatchAllocationService;
import com.admitflow.application.MeritRankingService;
import com.admitflow.application.MeritRankingService.ApplicantScore;

class BatchAllocationServiceTest {

    private final MeritRankingService rankingService =
            new MeritRankingService();

    private final BatchAllocationService allocationService =
            new BatchAllocationService();

    @Test
    void shouldAllocate300ApplicantsIntoCorrectBatches() {

        List<ApplicantScore> applicants = new ArrayList<>();

        for (int i = 1; i <= 300; i++) {
            applicants.add(new ApplicantScore(
                    "ASC" + String.format("%04d", i),
                    BigDecimal.valueOf(301 - i)
            ));
        }

        var ranked = rankingService.rankApplicants(applicants);

        var firstRun = allocationService.allocate(ranked);
        var secondRun = allocationService.allocate(ranked);

        // Verify repeated allocation gives the same result.
        assertEquals(firstRun, secondRun);

        // Verify total applicants.
        assertEquals(300, firstRun.size());

        // Verify STAR batch has 60 applicants.
        assertEquals(
                60,
                firstRun.stream()
                        .filter(a -> a.batchType().equals("STAR"))
                        .count()
        );

        // Verify REGULAR batch 1 has 120 applicants.
        assertEquals(
                120,
                firstRun.stream()
                        .filter(a -> a.batchType().equals("REGULAR")
                                && a.batchNumber() == 1)
                        .count()
        );

        // Verify REGULAR batch 2 has 120 applicants.
        assertEquals(
                120,
                firstRun.stream()
                        .filter(a -> a.batchType().equals("REGULAR")
                                && a.batchNumber() == 2)
                        .count()
        );

        // Verify first 60 applicants are in STAR.
        assertTrue(firstRun.get(0).batchType().equals("STAR"));
        assertTrue(firstRun.get(59).batchType().equals("STAR"));

        // Verify the 61st applicant is in REGULAR.
        assertTrue(firstRun.get(60).batchType().equals("REGULAR"));
    }
@Test
void shouldProduceIdenticalAllotmentForSameFiveApplicants() {

    List<ApplicantScore> applicants = List.of(
            new ApplicantScore("ASC1005", new BigDecimal("230")),
            new ApplicantScore("ASC1003", new BigDecimal("210")),
            new ApplicantScore("ASC1002", new BigDecimal("210")),
            new ApplicantScore("ASC1004", new BigDecimal("150")),
            new ApplicantScore("ASC1001", new BigDecimal("180"))
    );

    // First complete run: ranking + allocation.
    var firstRanking = rankingService.rankApplicants(applicants);
    var firstAllotment = allocationService.allocate(firstRanking);

    // Second complete run: ranking + allocation.
    var secondRanking = rankingService.rankApplicants(applicants);
    var secondAllotment = allocationService.allocate(secondRanking);

    // Both complete results must be identical.
    assertEquals(firstRanking, secondRanking);
    assertEquals(firstAllotment, secondAllotment);

    // Verify expected merit order.
    assertEquals(
            List.of("ASC1005", "ASC1002", "ASC1003",
                    "ASC1001", "ASC1004"),
            firstAllotment.stream()
                    .map(a -> a.applicant().applicant().enrolmentNumber())
                    .toList()
    );

    // All five applicants should be assigned to STAR
    // because the STAR capacity is 60.
    assertEquals(
            5,
            firstAllotment.stream()
                    .filter(a -> a.batchType().equals("STAR"))
                    .count()
    );
}
}