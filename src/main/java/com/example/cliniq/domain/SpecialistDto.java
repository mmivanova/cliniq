package com.example.cliniq.domain;

public record SpecialistDto(
        String ontologyClass,
        String displayName,
        String department,
        String contact
) {
}
