package com.example.cliniq.domain;

import java.util.List;

public record CandidateSummaryDto(
        String conversationId,
        List<String> normalizedSymptoms,
        List<DiseaseCandidateDto> topDiseases
) {
}
