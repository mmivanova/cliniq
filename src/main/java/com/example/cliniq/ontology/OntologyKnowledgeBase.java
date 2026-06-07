package com.example.cliniq.ontology;

import com.example.cliniq.domain.AddDiseaseRequestDto;
import com.example.cliniq.domain.AddSpecialistRequestDto;
import com.example.cliniq.domain.AddSymptomRequestDto;
import com.example.cliniq.domain.OntologyAdminSnapshotDto;
import com.example.cliniq.domain.OntologyOptionDto;
import com.example.cliniq.domain.SpecialistDto;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAnnotation;
import org.semanticweb.owlapi.model.OWLAnnotationAssertionAxiom;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDeclarationAxiom;
import org.semanticweb.owlapi.model.OWLDocumentFormat;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.formats.OWLXMLDocumentFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class OntologyKnowledgeBase {

    private static final String HAS_SYMPTOM = "hasSymptom";
    private static final String IS_TREATED_BY = "isTreatedBy";
    private static final String AFFECTS_BODY_SYSTEM = "affectsBodySystem";
    private static final String PATHOGNOMONIC_SYMPTOM = "PathognomonicSymptom";
    private static final String MEDICAL_SPECIALIST = "MedicalSpecialist";
    private static final String FALLBACK_SPECIALIST = "GeneralPractitioner";
    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("([a-z])([A-Z])");

    private final Resource ontologyResource;
    private final Map<String, String> symptomAliasToCode = new LinkedHashMap<>();
    private final Map<String, String> diseaseCodeToName = new LinkedHashMap<>();
    private final Map<String, String> symptomCodeToName = new LinkedHashMap<>();
    private final Map<String, String> bodySystemToDiseaseCategory = new LinkedHashMap<>();
    private final List<DiseaseProfile> diseaseProfiles = new ArrayList<>();

    private OWLOntologyManager ontologyManager;
    private OWLOntology ontology;
    private Path ontologyFile;

    public OntologyKnowledgeBase(@Value("${cliniq.ontology.location}") Resource ontologyResource) {
        this.ontologyResource = ontologyResource;
    }

    @PostConstruct
    void load() {
        try {
            Path resourceFile = ontologyResource.getFile().toPath();
            Path sourceFile = Path.of("src", "main", "resources", ontologyResource.getFilename());
            ontologyFile = Files.isRegularFile(sourceFile) && Files.isWritable(sourceFile)
                    ? sourceFile
                    : resourceFile;
            ontologyManager = OWLManager.createOWLOntologyManager();
            ontology = ontologyManager.loadOntologyFromOntologyDocument(ontologyFile.toFile());
            indexOntology();
        } catch (IOException | OWLOntologyCreationException exception) {
            throw new IllegalStateException("Failed to load ontology from " + ontologyResource, exception);
        }
    }

    public List<DiseaseProfile> getDiseaseProfiles() {
        return List.copyOf(diseaseProfiles);
    }

    public List<String> getSymptomDisplayNames() {
        return new ArrayList<>(symptomCodeToName.values());
    }

    public Set<String> normalizeSymptoms(List<String> rawSymptoms) {
        if (rawSymptoms == null) {
            return Set.of();
        }

        Set<String> normalized = new LinkedHashSet<>();
        for (String rawSymptom : rawSymptoms) {
            String code = symptomAliasToCode.get(normalizeKey(rawSymptom));
            if (code != null) {
                normalized.add(code);
            }
        }
        return normalized;
    }

    public String symptomDisplayName(String symptomCode) {
        return symptomCodeToName.getOrDefault(symptomCode, humanizeFragment(symptomCode));
    }

    public String diseaseDisplayName(String diseaseCode) {
        return diseaseCodeToName.getOrDefault(diseaseCode, humanizeFragment(diseaseCode));
    }

    public Optional<DiseaseProfile> diseaseByCode(String diseaseCode) {
        return diseaseProfiles.stream()
                .filter(profile -> profile.diseaseCode().equals(diseaseCode))
                .findFirst();
    }

    public synchronized OntologyAdminSnapshotDto getAdminSnapshot() {
        return new OntologyAdminSnapshotDto(getSymptomOptions(), getDiseaseOptions(), getBodySystemOptions(), getSpecialistOptions());
    }

    /**
     * Resolves a specialist directly from the ontology by its class short form.
     * Returns empty when no matching {@code MedicalSpecialist} subclass exists.
     */
    public synchronized Optional<SpecialistDto> findSpecialist(String ontologyClass) {
        if (ontologyClass == null || ontologyClass.isBlank()) {
            return Optional.empty();
        }
        String target = ontologyClass.trim();
        return ontology.classesInSignature()
                .filter(owlClass -> {
                    String shortForm = extractShortForm(owlClass.getIRI());
                    return shortForm.equalsIgnoreCase(target) && isSpecialistClass(owlClass, shortForm);
                })
                .findFirst()
                .map(this::toSpecialistDto);
    }

    /**
     * Returns the default specialist (general practitioner) sourced from the ontology,
     * falling back to a hard-coded record only if the class is missing.
     */
    public synchronized SpecialistDto fallbackSpecialist() {
        return findSpecialist(FALLBACK_SPECIALIST)
                .orElseGet(() -> new SpecialistDto(
                        FALLBACK_SPECIALIST,
                        "General practitioner",
                        "General practice",
                        "gp@cliniq.local"
                ));
    }

    private boolean isSpecialistClass(OWLClass owlClass, String shortForm) {
        if (MEDICAL_SPECIALIST.equals(shortForm)) {
            return false;
        }
        return ontology.subClassAxiomsForSubClass(owlClass)
                .anyMatch(axiom -> !axiom.getSuperClass().isAnonymous()
                        && MEDICAL_SPECIALIST.equals(extractShortForm(axiom.getSuperClass().asOWLClass().getIRI())));
    }

    private SpecialistDto toSpecialistDto(OWLClass owlClass) {
        String shortForm = extractShortForm(owlClass.getIRI());
        String displayName = displayName(owlClass);
        String department = humanizeFragment(shortForm);
        return new SpecialistDto(shortForm, displayName, department, deriveContact(shortForm));
    }

    private String deriveContact(String shortForm) {
        String slug = normalizeKey(humanizeFragment(shortForm));
        if (slug.isBlank()) {
            slug = "clinic";
        }
        return slug + "@cliniq.local";
    }

    public synchronized void deleteSymptom(String code) {
        OWLClass owlClass = findClassByShortForm(code)
                .orElseThrow(() -> new IllegalArgumentException("Symptom not found: " + code));
        String shortForm = extractShortForm(owlClass.getIRI());
        if (!shortForm.endsWith("Symptom") || shortForm.equals("Symptom")) {
            throw new IllegalArgumentException("Not a symptom: " + code);
        }
        removeClassAndReferences(owlClass);
        saveAndReindex();
    }

    public synchronized void deleteSpecialist(String code) {
        OWLClass owlClass = findClassByShortForm(code)
                .orElseThrow(() -> new IllegalArgumentException("Specialist not found: " + code));
        if (!isSpecialistClass(owlClass, extractShortForm(owlClass.getIRI()))) {
            throw new IllegalArgumentException("Not a specialist: " + code);
        }
        removeClassOwn(owlClass);
        saveAndReindex();
    }

    public synchronized void deleteDisease(String code) {
        OWLClass owlClass = findClassByShortForm(code)
                .orElseThrow(() -> new IllegalArgumentException("Disease not found: " + code));
        String shortForm = extractShortForm(owlClass.getIRI());
        if (!shortForm.endsWith("Disease") || shortForm.equals("Disease")) {
            throw new IllegalArgumentException("Not a disease: " + code);
        }
        removeClassAndReferences(owlClass);
        saveAndReindex();
    }

    private void removeClassOwn(OWLClass owlClass) {
        ontology.subClassAxiomsForSubClass(owlClass)
                .collect(Collectors.toList())
                .forEach(axiom -> ontologyManager.removeAxiom(ontology, axiom));
        ontology.axioms(owlClass)
                .collect(Collectors.toList())
                .forEach(axiom -> ontologyManager.removeAxiom(ontology, axiom));
        ontology.annotationAssertionAxioms(owlClass.getIRI())
                .collect(Collectors.toList())
                .forEach(axiom -> ontologyManager.removeAxiom(ontology, axiom));
    }

    private void removeClassAndReferences(OWLClass owlClass) {
        ontology.referencingAxioms(owlClass)
                .collect(Collectors.toList())
                .forEach(axiom -> ontologyManager.removeAxiom(ontology, axiom));
        ontology.annotationAssertionAxioms(owlClass.getIRI())
                .collect(Collectors.toList())
                .forEach(axiom -> ontologyManager.removeAxiom(ontology, axiom));
    }

    public synchronized void addSymptom(AddSymptomRequestDto request) {
        String symptomCode = normalizeEntityCode(request.code(), request.displayName(), "Symptom");
        ensureClassExists(symptomCode, "Symptom");
        saveAndReindex();
    }

    public synchronized void addSpecialist(AddSpecialistRequestDto request) {
        String specialistCode = normalizeEntityCode("", request.displayName(), "MedicalSpecialist");
        OWLClass specialistClass = ensureClassExists(specialistCode, "MedicalSpecialist");

        List<String> bodySystemCodes = request.bodySystemCodes() == null ? List.of() : request.bodySystemCodes();
        if (!bodySystemCodes.isEmpty()) {
            OWLDataFactory dataFactory = ontologyManager.getOWLDataFactory();
            OWLObjectPropertyExpression managesBodySystem = dataFactory.getOWLObjectProperty(classIri("managesBodySystem"));
            for (String bodySystemCode : bodySystemCodes) {
                findClassByShortForm(bodySystemCode).ifPresent(bodySystemClass ->
                        ontologyManager.addAxiom(ontology, dataFactory.getOWLSubClassOfAxiom(
                                specialistClass,
                                dataFactory.getOWLObjectSomeValuesFrom(managesBodySystem, bodySystemClass)
                        ))
                );
            }
        }
        saveAndReindex();
    }

    public synchronized void addDisease(AddDiseaseRequestDto request) {
        String diseaseCode = normalizeEntityCode(request.code(), request.displayName(), "Disease");

        String rawSpecialistCode = request.specialistCode();
        if (rawSpecialistCode == null || rawSpecialistCode.isBlank()) {
            throw new IllegalArgumentException("Please select a specialist.");
        }
        OWLClass specialistClass = findClassByShortForm(rawSpecialistCode)
                .orElseThrow(() -> new IllegalArgumentException("Specialist not found: " + rawSpecialistCode));

        OWLClass diseaseClass = ensureClassExists(diseaseCode, "Disease");

        List<String> symptomCodes = request.symptomCodes() == null ? List.of() : request.symptomCodes();
        if (symptomCodes.isEmpty()) {
            throw new IllegalArgumentException("At least one symptom must be selected.");
        }

        OWLDataFactory dataFactory = ontologyManager.getOWLDataFactory();
        OWLClass diseaseRoot = dataFactory.getOWLClass(classIri("Disease"));
        OWLObjectPropertyExpression hasSymptom = dataFactory.getOWLObjectProperty(classIri(HAS_SYMPTOM));
        OWLObjectPropertyExpression isTreatedBy = dataFactory.getOWLObjectProperty(classIri(IS_TREATED_BY));

        for (String rawSymptomCode : symptomCodes) {
            OWLClass symptomClass = findClassByShortForm(rawSymptomCode).orElse(null);
            if (symptomClass == null) {
                symptomClass = findClassByShortForm(rawSymptomCode + "Symptom").orElse(null);
            }
            if (symptomClass == null) {
                throw new IllegalArgumentException("Unknown symptom: " + rawSymptomCode);
            }
            OWLAxiom axiom = dataFactory.getOWLSubClassOfAxiom(
                    diseaseClass,
                    dataFactory.getOWLObjectSomeValuesFrom(hasSymptom, symptomClass)
            );
            ontologyManager.addAxiom(ontology, axiom);
        }

        ontologyManager.addAxiom(ontology, dataFactory.getOWLSubClassOfAxiom(diseaseClass, diseaseRoot));
        ontologyManager.addAxiom(ontology, dataFactory.getOWLSubClassOfAxiom(
                diseaseClass,
                dataFactory.getOWLObjectSomeValuesFrom(isTreatedBy, specialistClass)
        ));

        List<String> bodySystemCodes = request.bodySystemCodes() == null ? List.of() : request.bodySystemCodes();
        for (String bodySystemCode : bodySystemCodes) {
            String categoryCode = bodySystemToDiseaseCategory.get(bodySystemCode);
            if (categoryCode != null) {
                OWLClass categoryClass = dataFactory.getOWLClass(classIri(categoryCode));
                ontologyManager.addAxiom(ontology, dataFactory.getOWLSubClassOfAxiom(diseaseClass, categoryClass));
            }
        }
        saveAndReindex();
    }

    private void indexOntology() {
        symptomAliasToCode.clear();
        diseaseCodeToName.clear();
        symptomCodeToName.clear();
        bodySystemToDiseaseCategory.clear();
        diseaseProfiles.clear();

        ontology.axioms(AxiomType.EQUIVALENT_CLASSES).forEach(axiom -> {
            axiom.classExpressions()
                    .filter(expr -> !expr.isAnonymous())
                    .map(expr -> expr.asOWLClass())
                    .filter(cls -> {
                        String sf = extractShortForm(cls.getIRI());
                        return sf.endsWith("Disease") && !sf.equals("Disease");
                    })
                    .findFirst()
                    .ifPresent(diseaseCategory -> {
                        String categoryCode = extractShortForm(diseaseCategory.getIRI());
                        axiom.classExpressions()
                                .filter(OWLClassExpression::isAnonymous)
                                .filter(expr -> expr instanceof OWLObjectIntersectionOf)
                                .flatMap(expr -> ((OWLObjectIntersectionOf) expr).operands())
                                .filter(op -> op instanceof OWLObjectSomeValuesFrom)
                                .map(op -> (OWLObjectSomeValuesFrom) op)
                                .filter(svf -> !svf.getProperty().isAnonymous()
                                        && AFFECTS_BODY_SYSTEM.equals(extractShortForm(svf.getProperty().asOWLObjectProperty().getIRI()))
                                        && svf.getFiller() instanceof OWLClass)
                                .forEach(svf -> {
                                    String systemCode = extractShortForm(((OWLClass) svf.getFiller()).getIRI());
                                    bodySystemToDiseaseCategory.put(systemCode, categoryCode);
                                });
                    });
        });

        List<OWLClass> classes = ontology.classesInSignature().collect(Collectors.toList());
        Map<String, OWLClass> symptomClasses = new LinkedHashMap<>();
        Map<String, OWLClass> diseaseClasses = new LinkedHashMap<>();

        for (OWLClass owlClass : classes) {
            String shortForm = extractShortForm(owlClass.getIRI());
            if (shortForm.endsWith("Symptom") && !shortForm.equals("Symptom")) {
                symptomClasses.put(shortForm, owlClass);
            } else if (shortForm.endsWith("Disease") && !shortForm.equals("Disease")) {
                diseaseClasses.put(shortForm, owlClass);
            }
        }

        for (Map.Entry<String, OWLClass> entry : symptomClasses.entrySet()) {
            String code = entry.getKey();
            String displayName = displayName(entry.getValue());
            symptomCodeToName.put(code, displayName);
            registerAliases(code, displayName, symptomAliasToCode);
        }

        for (Map.Entry<String, OWLClass> entry : diseaseClasses.entrySet()) {
            String diseaseCode = entry.getKey();
            OWLClass diseaseClass = entry.getValue();
            String diseaseName = displayName(diseaseClass);
            diseaseCodeToName.put(diseaseCode, diseaseName);

            Set<String> symptomCodes = new LinkedHashSet<>();
            Set<String> pathognomonicSymptomCodes = new LinkedHashSet<>();
            String specialistClass = null;
            String specialistName = null;

            for (var axiom : ontology.subClassAxiomsForSubClass(diseaseClass).collect(Collectors.toList())) {
                var superClass = axiom.getSuperClass();
                if (superClass instanceof OWLObjectSomeValuesFrom someValuesFrom) {
                    OWLObjectPropertyExpression property = someValuesFrom.getProperty();
                    if (!property.isAnonymous()) {
                        String propertyCode = extractShortForm(property.asOWLObjectProperty().getIRI());
                        if (someValuesFrom.getFiller() instanceof OWLClass filler) {
                            String fillerCode = extractShortForm(filler.getIRI());
                            if (HAS_SYMPTOM.equals(propertyCode)) {
                                symptomCodes.add(fillerCode);
                                if (isPathognomonicSymptom(filler)) {
                                    pathognomonicSymptomCodes.add(fillerCode);
                                }
                            } else if (IS_TREATED_BY.equals(propertyCode)) {
                                specialistClass = fillerCode;
                                specialistName = displayName(filler);
                            }
                        }
                    }
                }
            }

            diseaseProfiles.add(new DiseaseProfile(
                    diseaseCode,
                    diseaseName,
                    Set.copyOf(symptomCodes),
                    Set.copyOf(pathognomonicSymptomCodes),
                    specialistClass,
                    specialistName
            ));
        }
    }

    private List<OntologyOptionDto> getSymptomOptions() {
        List<OntologyOptionDto> options = new ArrayList<>();
        for (Map.Entry<String, String> entry : symptomCodeToName.entrySet()) {
            options.add(new OntologyOptionDto(entry.getKey(), entry.getValue()));
        }
        return options;
    }

    private List<OntologyOptionDto> getBodySystemOptions() {
        List<OntologyOptionDto> options = new ArrayList<>();
        ontology.classesInSignature()
                .filter(owlClass -> {
                    String shortForm = extractShortForm(owlClass.getIRI());
                    if (shortForm.equals("BodySystem")) return false;
                    return ontology.subClassAxiomsForSubClass(owlClass)
                            .anyMatch(ax -> !ax.getSuperClass().isAnonymous()
                                    && "BodySystem".equals(extractShortForm(ax.getSuperClass().asOWLClass().getIRI())));
                })
                .forEach(owlClass -> options.add(new OntologyOptionDto(
                        extractShortForm(owlClass.getIRI()), displayName(owlClass))));
        return options;
    }

    private List<OntologyOptionDto> getDiseaseOptions() {
        List<OntologyOptionDto> options = new ArrayList<>();
        for (Map.Entry<String, String> entry : diseaseCodeToName.entrySet()) {
            options.add(new OntologyOptionDto(entry.getKey(), entry.getValue()));
        }
        return options;
    }

    private List<OntologyOptionDto> getSpecialistOptions() {
        List<OntologyOptionDto> options = new ArrayList<>();
        ontology.classesInSignature().forEach(owlClass -> {
            String shortForm = extractShortForm(owlClass.getIRI());
            if (isSpecialistClass(owlClass, shortForm)) {
                options.add(new OntologyOptionDto(shortForm, displayName(owlClass)));
            }
        });
        return options;
    }

    private OWLClass ensureClassExists(String code, String parentCode) {
        OWLDataFactory dataFactory = ontologyManager.getOWLDataFactory();
        IRI classIri = classIri(code);
        OWLClass owlClass = dataFactory.getOWLClass(classIri);

        if (!ontology.containsClassInSignature(classIri)) {
            ontologyManager.addAxiom(ontology, dataFactory.getOWLDeclarationAxiom(owlClass));
            OWLClass parentClass = dataFactory.getOWLClass(classIri(parentCode));
            ontologyManager.addAxiom(ontology, dataFactory.getOWLSubClassOfAxiom(owlClass, parentClass));
        }

        return owlClass;
    }

    private Optional<OWLClass> findClassByShortForm(String shortForm) {
        if (shortForm == null || shortForm.isBlank()) {
            return Optional.empty();
        }
        IRI iri = classIri(shortForm.trim());
        if (ontology.containsClassInSignature(iri)) {
            return Optional.of(ontologyManager.getOWLDataFactory().getOWLClass(iri));
        }
        return ontology.classesInSignature()
                .filter(owlClass -> shortForm.equals(extractShortForm(owlClass.getIRI())))
                .findFirst();
    }

    private void saveAndReindex() {
        try {
            OWLDocumentFormat format = ontologyManager.getOntologyFormat(ontology);
            if (format == null) {
                format = new OWLXMLDocumentFormat();
            }
            ontologyManager.saveOntology(ontology, format, IRI.create(ontologyFile.toUri()));
            indexOntology();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to save ontology.", exception);
        }
    }

    private IRI classIri(String shortForm) {
        String base = ontology.getOntologyID().getOntologyIRI()
                .orElseThrow(() -> new IllegalStateException("Ontology IRI is missing."))
                .toString();
        String separator = base.endsWith("#") || base.endsWith("/") ? "" : "#";
        return IRI.create(base + separator + shortForm);
    }

    private String normalizeEntityCode(String rawCode, String displayName, String suffix) {
        String source = firstNonBlank(rawCode, displayName);
        if (source == null) {
            throw new IllegalArgumentException("Code or display name is required.");
        }

        StringBuilder builder = new StringBuilder();
        for (String part : source.trim().split("[^A-Za-z0-9]+")) {
            if (part.isBlank()) {
                continue;
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1));
            }
        }

        if (builder.length() == 0) {
            builder.append(suffix);
        }

        String normalized = builder.toString();
        if (!normalized.endsWith(suffix)) {
            normalized = normalized + suffix;
        }
        return normalized;
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }

    private boolean isPathognomonicSymptom(OWLClass symptomClass) {
        return ontology.subClassAxiomsForSubClass(symptomClass)
                .anyMatch(axiom -> !axiom.getSuperClass().isAnonymous()
                        && PATHOGNOMONIC_SYMPTOM.equals(extractShortForm(axiom.getSuperClass().asOWLClass().getIRI())));
    }

    private String displayName(OWLClass owlClass) {
        String label = ontology.annotationAssertionAxioms(owlClass.getIRI())
                .filter(this::isLabelAssertion)
                .map(OWLAnnotationAssertionAxiom::getValue)
                .filter(value -> value.isLiteral())
                .map(value -> value.asLiteral().orElseThrow().getLiteral())
                .findFirst()
                .orElse(null);

        if (label != null && !label.isBlank()) {
            return label;
        }
        return humanizeFragment(extractShortForm(owlClass.getIRI()));
    }

    private boolean isLabelAssertion(OWLAnnotationAssertionAxiom axiom) {
        return axiom.getProperty().isLabel();
    }

    private void registerAliases(String code, String displayName, Map<String, String> aliases) {
        aliases.put(normalizeKey(code), code);
        aliases.put(normalizeKey(displayName), code);
        aliases.put(normalizeKey(humanizeFragment(code)), code);
    }

    private String humanizeFragment(String fragment) {
        String withoutSuffix = fragment
                .replaceAll("(Symptom|Disease|Specialist|System)$", "");
        return CAMEL_CASE_PATTERN.matcher(withoutSuffix)
                .replaceAll("$1 $2")
                .trim();
    }

    /**
     * Extracts the short form (local name) from an IRI, handling both
     * hash-based (#Name) and slash-based (/Name) IRIs correctly.
     * Falls back to OWL API's getShortForm() if no separator is found.
     */
    private static String extractShortForm(IRI iri) {
        String iriStr = iri.toString();
        int hashIndex = iriStr.lastIndexOf('#');
        if (hashIndex >= 0 && hashIndex < iriStr.length() - 1) {
            return iriStr.substring(hashIndex + 1);
        }
        int slashIndex = iriStr.lastIndexOf('/');
        if (slashIndex >= 0 && slashIndex < iriStr.length() - 1) {
            return iriStr.substring(slashIndex + 1);
        }
        return iri.getShortForm();
    }

    public static String normalizeKey(String rawValue) {
        if (rawValue == null) {
            return "";
        }
        return rawValue.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }
}
