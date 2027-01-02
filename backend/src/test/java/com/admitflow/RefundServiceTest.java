
package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.admitflow.application.RefundService;

class RefundServiceTest {

    private final RefundService service = new RefundService();

    @Test
    void calculatesRefundForWithdrawalAfterThreeMonthsOfTenMonthCourse() {

        BigDecimal tuitionPaid = new BigDecimal("100000");
        int monthsCompleted = 3;
        int totalCourseMonths = 10;

        BigDecimal expectedRefund = new BigDecimal("70000");

        assertEquals(
                0,
                expectedRefund.compareTo(
                        service.calculateRefund(
                                tuitionPaid,
                                monthsCompleted,
                                totalCourseMonths
                        )
                )
        );
    }

    @Test
    void givesNoRefundAfterHalfTheCourseHasRun() {

        BigDecimal tuitionPaid = new BigDecimal("100000");

        assertEquals(
                0,
                service.calculateRefund(
                        tuitionPaid, 5, 10
                ).compareTo(BigDecimal.ZERO)
        );
    }

    @Test
    void givesNoRefundAfterMoreThanHalfTheCourseHasRun() {

        BigDecimal tuitionPaid = new BigDecimal("100000");

        assertEquals(
                0,
                service.calculateRefund(
                        tuitionPaid, 7, 10
                ).compareTo(BigDecimal.ZERO)
        );
    }
    @Test
    void givesRefundWhenJustBeforeHalfTheCourseHasRun() {

        BigDecimal result = service.calculateRefund(
                new BigDecimal("100000"),
                4,
                10
        );

        assertEquals(
                0,
                new BigDecimal("60000").compareTo(result)
        );
    }

    @Test
    void givesNoRefundWhenExactlyHalfTheCourseHasRun() {

        BigDecimal result = service.calculateRefund(
                new BigDecimal("100000"),
                5,
                10
        );

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(result)
        );
    }
}
