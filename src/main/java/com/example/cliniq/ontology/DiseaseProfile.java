package com.example.cliniq.ontology;

import java.util.Set;

public record DiseaseProfile(
        String diseaseCode,
        String diseaseName,
        Set<String> symptomCodes,
        Set<String> pathognomonicSymptomCodes,
        String specialistClass,
        String specialistName
) {
}
