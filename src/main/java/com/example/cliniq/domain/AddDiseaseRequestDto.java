package com.example.cliniq.domain;

import java.util.List;

public record AddDiseaseRequestDto(
        String code,
        String displayName,
        List<String> symptomCodes,
        List<String> bodySystemCodes,
        String specialistCode,
        String specialistDisplayName
) {
}
