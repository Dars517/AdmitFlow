
package com.admitflow.application;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class MeritRankingService {

    public record ApplicantScore(
            String enrolmentNumber,
            BigDecimal asatScore) {
    }

    public record RankedApplicant(
            int rank,
            ApplicantScore applicant) {
    }

    public List<RankedApplicant> rankApplicants(
            List<ApplicantScore> applicants) {

        if (applicants == null) {
            throw new IllegalArgumentException(
                    "Applicant list cannot be null");
        }

        return applicants.stream()
                .sorted(
                        Comparator.comparing(
                                ApplicantScore::asatScore,
                                Comparator.reverseOrder())
                        .thenComparing(
                                ApplicantScore::enrolmentNumber)
                )
                .map(new java.util.function.Function<ApplicantScore, RankedApplicant>() {
                    private int rank = 0;

                    @Override
                    public RankedApplicant apply(ApplicantScore applicant) {
                        rank++;
                        return new RankedApplicant(rank, applicant);
                    }
                })
                .toList();
    }
}
