
package com.admitflow.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

@Service
public class RefundService {

    public BigDecimal calculateRefund(
            BigDecimal tuitionPaid,
            int monthsCompleted,
            int totalCourseMonths) {

        if (tuitionPaid == null || tuitionPaid.signum() < 0) {
            throw new IllegalArgumentException(
                    "Tuition paid cannot be null or negative");
        }

        if (totalCourseMonths <= 0) {
            throw new IllegalArgumentException(
                    "Total course months must be greater than zero");
        }

        if (monthsCompleted < 0
                || monthsCompleted > totalCourseMonths) {
            throw new IllegalArgumentException(
                    "Invalid completed course months");
        }

        // No refund after half the course has run.
        if (monthsCompleted * 2 >= totalCourseMonths) {
            return BigDecimal.ZERO;
        }

        BigDecimal completedCourseShare =
                BigDecimal.valueOf(monthsCompleted)
                        .divide(
                                BigDecimal.valueOf(totalCourseMonths),
                                4,
                                RoundingMode.HALF_UP
                        );

        return tuitionPaid
                .multiply(BigDecimal.ONE.subtract(completedCourseShare))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
