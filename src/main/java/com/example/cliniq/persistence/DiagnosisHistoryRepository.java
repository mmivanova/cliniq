package com.example.cliniq.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DiagnosisHistoryRepository extends JpaRepository<DiagnosisHistoryEntry, Long> {
}
