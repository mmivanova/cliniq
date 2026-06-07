package com.example.cliniq.service;

import com.example.cliniq.domain.SpecialistDto;
import com.example.cliniq.ontology.OntologyKnowledgeBase;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class SpecialistCatalogService {

    private final OntologyKnowledgeBase knowledgeBase;

    public SpecialistCatalogService(OntologyKnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    public Optional<SpecialistDto> findProfile(String ontologyClass) {
        return knowledgeBase.findSpecialist(ontologyClass);
    }

    public SpecialistDto fallbackDto() {
        return knowledgeBase.fallbackSpecialist();
    }
}
