package com.example.cliniq.domain;

import java.util.List;

public record AddSpecialistRequestDto(
        String displayName,
        List<String> bodySystemCodes
) {
}
