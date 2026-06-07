package com.example.cliniq.ontology;

import com.example.cliniq.domain.DiagnosisRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
class OntologyDiagnosisEngineTest {

    @Autowired
    private OntologyDiagnosisEngine engine;

    @Test
    void ranksMeaslesHighestForKoplikSpotsAndFever() {
        var summary = engine.evaluate(new DiagnosisRequestDto(
                "test-conversation",
                List.of("Koplik spots", "fever", "cough")
        ));

        assertFalse(summary.topDiseases().isEmpty());
        assertEquals("MeaslesDisease", summary.topDiseases().get(0).diseaseCode());
    }
}
