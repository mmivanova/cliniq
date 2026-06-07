package com.example.cliniq.agent;

import com.example.cliniq.config.SpringContext;
import com.example.cliniq.domain.CandidateSummaryDto;
import com.example.cliniq.domain.DiagnosisResultDto;
import com.example.cliniq.domain.DiseaseCandidateDto;
import com.example.cliniq.domain.SpecialistDto;
import com.example.cliniq.service.DiagnosisResultBroker;
import com.example.cliniq.service.SpecialistCatalogService;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import java.util.List;
import java.util.stream.Collectors;

public class ReferralAgent extends Agent {

    private transient SpecialistCatalogService specialistCatalogService;
    private transient JadeMessageCodec codec;

    @Override
    protected void setup() {
        specialistCatalogService = SpringContext.getBean(SpecialistCatalogService.class);
        codec = SpringContext.getBean(JadeMessageCodec.class);

        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage message = receive();
                if (message == null) {
                    block();
                    return;
                }
                if (message.getPerformative() == ACLMessage.PROPOSE) {
                    CandidateSummaryDto summary = codec.read(message.getContent(), CandidateSummaryDto.class);
                    DiagnosisResultDto result = buildResult(summary);
                    DiagnosisResultBroker.complete(result.conversationId(), result);
                }
            }
        });
    }

    private DiagnosisResultDto buildResult(CandidateSummaryDto summary) {
        List<DiseaseCandidateDto> enrichedCandidates = summary.topDiseases().stream()
                .map(this::enrichCandidate)
                .collect(Collectors.toList());

        SpecialistDto specialist = enrichedCandidates.isEmpty()
                ? specialistCatalogService.fallbackDto()
                : resolveSpecialist(enrichedCandidates.get(0).specialistClass());

        String explanation = enrichedCandidates.isEmpty()
                ? "No ontology candidates were available."
                : "Top candidate is " + enrichedCandidates.get(0).diseaseName() + ". Refer to " + specialist.displayName() + ".";

        return new DiagnosisResultDto(
                summary.conversationId(),
                summary.normalizedSymptoms(),
                enrichedCandidates,
                specialist,
                explanation
        );
    }

    private DiseaseCandidateDto enrichCandidate(DiseaseCandidateDto candidate) {
        SpecialistDto specialist = resolveSpecialist(candidate.specialistClass());
        return new DiseaseCandidateDto(
                candidate.diseaseCode(),
                candidate.diseaseName(),
                candidate.score(),
                candidate.matchedSymptoms(),
                candidate.pathognomonicHit(),
                candidate.specialistClass(),
                specialist.displayName(),
                candidate.rationale()
        );
    }

    private SpecialistDto resolveSpecialist(String ontologyClass) {
        return specialistCatalogService.findProfile(ontologyClass)
                .orElseGet(specialistCatalogService::fallbackDto);
    }

}
