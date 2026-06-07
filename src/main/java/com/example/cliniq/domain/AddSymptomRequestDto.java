package com.example.cliniq.domain;

public record AddSymptomRequestDto(
        String code,
        String displayName
) {
}
