package com.example.cliniq.domain;

import java.util.List;

public record DiseaseCandidateDto(
        String diseaseCode,
        String diseaseName,
        double score,
        List<String> matchedSymptoms,
        boolean pathognomonicHit,
        String specialistClass,
        String specialistName,
        String rationale
) {
}
