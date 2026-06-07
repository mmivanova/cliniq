package com.example.cliniq.domain;

import java.util.List;

public record DiagnosisRequestDto(
        String conversationId,
        List<String> symptoms
) {
}
