package com.example.cliniq.domain;

import java.util.List;

public record OntologyAdminSnapshotDto(
        List<OntologyOptionDto> symptoms,
        List<OntologyOptionDto> diseases,
        List<OntologyOptionDto> bodySystems,
        List<OntologyOptionDto> specialists
) {
}
