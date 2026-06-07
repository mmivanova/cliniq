package com.example.cliniq.domain;

import java.util.List;

public record NormalizedSymptomsDto(
        String conversationId,
        List<String> symptoms
) {
}
