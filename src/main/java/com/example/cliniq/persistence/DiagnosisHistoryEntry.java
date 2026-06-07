package com.example.cliniq.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "diagnosis_history")
public class DiagnosisHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String conversationId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Lob
    @Column(nullable = false)
    private String symptoms;

    @Lob
    @Column(nullable = false)
    private String topDiseases;

    @Column(nullable = false)
    private String specialist;

    protected DiagnosisHistoryEntry() {
    }

    public DiagnosisHistoryEntry(String conversationId, LocalDateTime createdAt, String symptoms, String topDiseases, String specialist) {
        this.conversationId = conversationId;
        this.createdAt = createdAt;
        this.symptoms = symptoms;
        this.topDiseases = topDiseases;
        this.specialist = specialist;
    }

    public Long getId() {
        return id;
    }
}
