package com.example.cliniq.web;

import com.example.cliniq.domain.AddDiseaseRequestDto;
import com.example.cliniq.domain.AddSpecialistRequestDto;
import com.example.cliniq.domain.AddSymptomRequestDto;
import com.example.cliniq.ontology.OntologyKnowledgeBase;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/ontology")
public class OntologyAdminController {

    private final OntologyKnowledgeBase knowledgeBase;

    public OntologyAdminController(OntologyKnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    @GetMapping
    public String showPage(Model model) {
        model.addAttribute("snapshot", knowledgeBase.getAdminSnapshot());
        return "admin";
    }

    @PostMapping("/symptoms")
    public String addSymptom(
            @RequestParam String displayName,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.addSymptom(new AddSymptomRequestDto("", displayName));
            redirectAttributes.addFlashAttribute("message", "Symptom added.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }

    @PostMapping("/symptoms/delete")
    public String deleteSymptom(
            @RequestParam String code,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.deleteSymptom(code);
            redirectAttributes.addFlashAttribute("message", "Symptom deleted.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }

    @PostMapping("/specialists/delete")
    public String deleteSpecialist(
            @RequestParam String code,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.deleteSpecialist(code);
            redirectAttributes.addFlashAttribute("message", "Specialist deleted successfully.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }

    @PostMapping("/diseases/delete")
    public String deleteDisease(
            @RequestParam String code,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.deleteDisease(code);
            redirectAttributes.addFlashAttribute("message", "Disease deleted.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }

    @PostMapping("/specialists")
    public String addSpecialist(
            @RequestParam String displayName,
            @RequestParam(required = false) List<String> bodySystemCodes,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.addSpecialist(new AddSpecialistRequestDto(displayName, bodySystemCodes));
            redirectAttributes.addFlashAttribute("message", "Specialist added.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }

    @PostMapping("/diseases")
    public String addDisease(
            @RequestParam String displayName,
            @RequestParam(required = false) List<String> symptomCodes,
            @RequestParam(required = false) List<String> bodySystemCodes,
            @RequestParam String specialistCode,
            RedirectAttributes redirectAttributes
    ) {
        try {
            knowledgeBase.addDisease(new AddDiseaseRequestDto(
                    "",
                    displayName,
                    symptomCodes,
                    bodySystemCodes,
                    specialistCode,
                    ""
            ));
            redirectAttributes.addFlashAttribute("message", "Disease added.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/ontology";
    }
}
