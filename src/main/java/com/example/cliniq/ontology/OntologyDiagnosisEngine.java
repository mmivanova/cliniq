package com.example.cliniq.ontology;

import com.example.cliniq.domain.CandidateSummaryDto;
import com.example.cliniq.domain.DiagnosisRequestDto;
import com.example.cliniq.domain.DiseaseCandidateDto;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class OntologyDiagnosisEngine {

    private final OntologyKnowledgeBase knowledgeBase;

    public OntologyDiagnosisEngine(OntologyKnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    public CandidateSummaryDto evaluate(DiagnosisRequestDto request) {
        Set<String> normalizedSymptoms = knowledgeBase.normalizeSymptoms(request.symptoms());

        List<DiseaseCandidateDto> rankedCandidates = new ArrayList<>();
        for (DiseaseProfile profile : knowledgeBase.getDiseaseProfiles()) {
            rankedCandidates.add(scoreProfile(profile, normalizedSymptoms));
        }

        rankedCandidates.sort(candidateComparator());
        if (rankedCandidates.size() > 3) {
            rankedCandidates = new ArrayList<>(rankedCandidates.subList(0, 3));
        }

        List<String> readableSymptoms = new ArrayList<>();
        for (String symptom : normalizedSymptoms) {
            readableSymptoms.add(knowledgeBase.symptomDisplayName(symptom));
        }

        return new CandidateSummaryDto(request.conversationId(), readableSymptoms, rankedCandidates);
    }

    private DiseaseCandidateDto scoreProfile(DiseaseProfile profile, Set<String> normalizedSymptoms) {
        Set<String> matchedSymptoms = new HashSet<>();
        for (String symptom : profile.symptomCodes()) {
            if (normalizedSymptoms.contains(symptom)) {
                matchedSymptoms.add(symptom);
            }
        }

        Set<String> matchedPathognomonicSymptoms = new HashSet<>();
        for (String symptom : profile.pathognomonicSymptomCodes()) {
            if (normalizedSymptoms.contains(symptom)) {
                matchedPathognomonicSymptoms.add(symptom);
            }
        }

        int totalSymptoms = Math.max(profile.symptomCodes().size(), 1);
        double score = (matchedSymptoms.size() * 10.0) + ((matchedSymptoms.size() * 100.0) / totalSymptoms);
        if (matchedSymptoms.isEmpty()) {
            score = 5.0;
        }

        if (!matchedPathognomonicSymptoms.isEmpty()) {
            score = score + (matchedPathognomonicSymptoms.size() * 120.0);
        }

        StringBuilder rationale = new StringBuilder();
        if (matchedSymptoms.isEmpty()) {
            rationale.append("No direct symptom overlap, but it is still a possible option.");
        } else {
            rationale.append("Matched symptoms: ");
            boolean first = true;
            for (String symptom : matchedSymptoms) {
                if (!first) {
                    rationale.append(", ");
                }
                rationale.append(knowledgeBase.symptomDisplayName(symptom));
                first = false;
            }
            rationale.append(".");
        }

        if (!matchedPathognomonicSymptoms.isEmpty()) {
            rationale.append(" Pathognomonic sign: ");
            boolean first = true;
            for (String symptom : matchedPathognomonicSymptoms) {
                if (!first) {
                    rationale.append(", ");
                }
                rationale.append(knowledgeBase.symptomDisplayName(symptom));
                first = false;
            }
            rationale.append(".");
        }

        List<String> readableMatchedSymptoms = new ArrayList<>();
        for (String symptom : matchedSymptoms) {
            readableMatchedSymptoms.add(knowledgeBase.symptomDisplayName(symptom));
        }

        return new DiseaseCandidateDto(
                profile.diseaseCode(),
                profile.diseaseName(),
                round(score),
                readableMatchedSymptoms,
                !matchedPathognomonicSymptoms.isEmpty(),
                profile.specialistClass(),
                profile.specialistName(),
                rationale.toString()
        );
    }

    private Comparator<DiseaseCandidateDto> candidateComparator() {
        return Comparator
                .comparing(DiseaseCandidateDto::score).reversed()
                .thenComparing(candidate -> candidate.matchedSymptoms().size(), Comparator.reverseOrder())
                .thenComparing(DiseaseCandidateDto::pathognomonicHit, Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.diseaseName().toLowerCase(Locale.ROOT));
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
