package com.example.cliniq.domain;

import java.util.List;

public record DiagnosisResultDto(
        String conversationId,
        List<String> normalizedSymptoms,
        List<DiseaseCandidateDto> topDiseases,
        SpecialistDto specialist,
        String summary
) {
}
