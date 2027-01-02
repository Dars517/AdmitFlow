
package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.admitflow.application.MeritRankingService;
import com.admitflow.application.MeritRankingService.ApplicantScore;
import com.admitflow.application.MeritRankingService.RankedApplicant;

class MeritRankingServiceTest {

    private final MeritRankingService service =
            new MeritRankingService();

    @Test
    void ranksApplicantsByScoreAndEnrolmentNumber() {

        List<ApplicantScore> applicants = List.of(
                new ApplicantScore("ASC1005", new BigDecimal("230")),
                new ApplicantScore("ASC1003", new BigDecimal("210")),
                new ApplicantScore("ASC1002", new BigDecimal("210")),
                new ApplicantScore("ASC1004", new BigDecimal("150")),
                new ApplicantScore("ASC1001", new BigDecimal("180"))
        );

        List<RankedApplicant> result =
                service.rankApplicants(applicants);

        assertEquals(
                List.of("ASC1005", "ASC1002", "ASC1003",
                        "ASC1001", "ASC1004"),
                result.stream()
                        .map(item -> item.applicant().enrolmentNumber())
                        .toList()
        );

        assertEquals(
                List.of(1, 2, 3, 4, 5),
                result.stream()
                        .map(RankedApplicant::rank)
                        .toList()
        );
    }

    @Test
    void repeatedRunsProduceIdenticalRankings() {

        List<ApplicantScore> applicants = List.of(
                new ApplicantScore("ASC1005", new BigDecimal("230")),
                new ApplicantScore("ASC1003", new BigDecimal("210")),
                new ApplicantScore("ASC1002", new BigDecimal("210")),
                new ApplicantScore("ASC1004", new BigDecimal("150")),
                new ApplicantScore("ASC1001", new BigDecimal("180"))
        );

        List<RankedApplicant> firstRun =
                service.rankApplicants(applicants);

        List<RankedApplicant> secondRun =
                service.rankApplicants(applicants);

        assertEquals(firstRun, secondRun);
    }

    @Test
    void returnsEmptyListForEmptyApplicants() {
        assertEquals(List.of(), service.rankApplicants(List.of()));
    }

    @Test
    void rejectsNullApplicantList() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.rankApplicants(null)
        );
    }

    @Test
    void rejectsNullApplicantEntry() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.rankApplicants(
                        Collections.singletonList(null)
                )
        );
    }

    @Test
    void rejectsNullAsatScore() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.rankApplicants(
                        List.of(new ApplicantScore("ASC1001", null))
                )
        );
    }

    @Test
    void rejectsNullEnrolmentNumber() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.rankApplicants(
                        List.of(new ApplicantScore(null, new BigDecimal("200")))
                )
        );
    }

    @Test
    void rejectsBlankEnrolmentNumber() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.rankApplicants(
                        List.of(new ApplicantScore(" ", new BigDecimal("200")))
                )
        );
    }
}
