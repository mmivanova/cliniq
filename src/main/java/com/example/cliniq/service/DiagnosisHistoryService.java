package com.example.cliniq.service;

import com.example.cliniq.domain.DiagnosisResultDto;
import com.example.cliniq.persistence.DiagnosisHistoryEntry;
import com.example.cliniq.persistence.DiagnosisHistoryRepository;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DiagnosisHistoryService {

    private final DiagnosisHistoryRepository repository;

    public DiagnosisHistoryService(DiagnosisHistoryRepository repository) {
        this.repository = repository;
    }

    public void save(DiagnosisResultDto result) {
        String symptoms = String.join(", ", result.normalizedSymptoms());
        String topDiseases = result.topDiseases().stream()
                .map(candidate -> candidate.diseaseName() + " (" + candidate.score() + ")")
                .collect(Collectors.joining("; "));
        String specialist = result.specialist().displayName();

        repository.save(new DiagnosisHistoryEntry(
                result.conversationId(),
                LocalDateTime.now(),
                symptoms,
                topDiseases,
                specialist
        ));
    }
}
