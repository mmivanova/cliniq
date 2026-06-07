package com.example.cliniq.web;

import com.example.cliniq.config.JadeRuntimeManager;
import com.example.cliniq.domain.DiagnosisRequestDto;
import com.example.cliniq.domain.DiagnosisResultDto;
import com.example.cliniq.service.DiagnosisHistoryService;
import com.example.cliniq.service.DiagnosisRequestQueue;
import com.example.cliniq.service.DiagnosisResultBroker;
import com.example.cliniq.ontology.OntologyKnowledgeBase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DiagnosisController {

    private final OntologyKnowledgeBase knowledgeBase;
    private final ObjectProvider<JadeRuntimeManager> jadeRuntimeManagerProvider;
    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DiagnosisRequestQueue diagnosisRequestQueue;
    private final Duration timeout;

    public DiagnosisController(
            OntologyKnowledgeBase knowledgeBase,
            ObjectProvider<JadeRuntimeManager> jadeRuntimeManagerProvider,
            DiagnosisHistoryService diagnosisHistoryService,
            DiagnosisRequestQueue diagnosisRequestQueue,
            @Value("${cliniq.diagnosis.timeout:PT15S}") Duration timeout
    ) {
        this.knowledgeBase = knowledgeBase;
        this.jadeRuntimeManagerProvider = jadeRuntimeManagerProvider;
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.diagnosisRequestQueue = diagnosisRequestQueue;
        this.timeout = timeout;
    }

    @GetMapping("/")
    public String showPage(Model model) {
        fillPage(model, List.of(), null, null);
        return "diagnosis";
    }

    @PostMapping("/diagnose")
    public String diagnose(@RequestParam(name = "symptoms", required = false) List<String> symptoms, Model model) {
        List<String> cleanedSymptoms = cleanSymptoms(symptoms);
        if (cleanedSymptoms.isEmpty()) {
            fillPage(model, cleanedSymptoms, null, "At least one symptom must be selected.");
            return "diagnosis";
        }

        try {
            ensureJadeRuntimeAvailable();
            String conversationId = DiagnosisResultBroker.startConversation();
            diagnosisRequestQueue.submit(new DiagnosisRequestDto(conversationId, cleanedSymptoms));
            DiagnosisResultDto result = DiagnosisResultBroker.await(conversationId, timeout);
            diagnosisHistoryService.save(result);
            fillPage(model, cleanedSymptoms, result, null);
        } catch (Exception exception) {
            fillPage(model, cleanedSymptoms, null, "Diagnosis failed. Check whether the backend is running.");
        }

        return "diagnosis";
    }

    private void fillPage(Model model, List<String> selectedSymptoms, DiagnosisResultDto result, String errorMessage) {
        model.addAttribute("allSymptoms", knowledgeBase.getSymptomDisplayNames());
        model.addAttribute("selectedSymptoms", selectedSymptoms);
        model.addAttribute("result", result);
        model.addAttribute("errorMessage", errorMessage);
    }

    private void ensureJadeRuntimeAvailable() {
        JadeRuntimeManager jadeRuntimeManager = jadeRuntimeManagerProvider.getIfAvailable();
        if (jadeRuntimeManager == null || jadeRuntimeManager.getMainContainer() == null) {
            throw new IllegalStateException("JADE runtime is not available.");
        }
    }

    private List<String> cleanSymptoms(List<String> symptoms) {
        if (symptoms == null) {
            return List.of();
        }

        LinkedHashSet<String> uniqueSymptoms = new LinkedHashSet<>();
        for (String symptom : symptoms) {
            if (symptom == null) {
                continue;
            }

            String cleaned = symptom.trim();
            if (!cleaned.isBlank()) {
                uniqueSymptoms.add(cleaned);
            }
        }

        return new ArrayList<>(uniqueSymptoms);
    }
}
