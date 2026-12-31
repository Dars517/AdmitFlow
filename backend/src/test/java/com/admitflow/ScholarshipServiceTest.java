package com.admitflow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.admitflow.application.ScholarshipService;

class ScholarshipServiceTest {

    private final ScholarshipService service =
            new ScholarshipService();

    @Test
    void givesThirtyPercentScholarshipForAsatScore182() {

        assertEquals(
                30,
                service.getScholarshipPercentage(182)
        );
    }

    @Test
    void givesFiftyPercentScholarshipForScore210AndAbove() {

        assertEquals(50, service.getScholarshipPercentage(210));
        assertEquals(50, service.getScholarshipPercentage(240));
    }

    @Test
    void givesThirtyPercentScholarshipForScores180To209() {

        assertEquals(30, service.getScholarshipPercentage(180));
        assertEquals(30, service.getScholarshipPercentage(209));
    }

    @Test
    void givesFifteenPercentScholarshipForScores150To179() {

        assertEquals(15, service.getScholarshipPercentage(150));
        assertEquals(15, service.getScholarshipPercentage(179));
    }

    @Test
    void givesNoScholarshipForScoresBelow150() {

        assertEquals(0, service.getScholarshipPercentage(149));
        assertEquals(0, service.getScholarshipPercentage(0));
    }
     @Test
    void rejectsNegativeAsatScore() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.getScholarshipPercentage(-1)
        );
    }

    @Test
    void rejectsAsatScoreAbove240() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.getScholarshipPercentage(241)
        );
    }
}
