package com.admitflow.application;

import org.springframework.stereotype.Service;

@Service
public class ScholarshipService {

    public int getScholarshipPercentage(int asatScore) {

        if (asatScore < 0 || asatScore > 240) {
            throw new IllegalArgumentException(
                    "ASAT score must be between 0 and 240");
        }

        if (asatScore >= 210) {
            return 50;
        }

        if (asatScore >= 180) {
            return 30;
        }

        if (asatScore >= 150) {
            return 15;
        }

        return 0;
    }
}
