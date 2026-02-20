package com.example.mentalhealth.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "journal_entry")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Journal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "patient_id")
    private Patient patient;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "mood_score")
    private Integer moodScore;

    @Column(name = "detected_issues", columnDefinition = "TEXT")
    private String detectedIssues;

    @Column(name = "ai_analysis", columnDefinition = "TEXT")
    private String aiAnalysis;

    @Column(name = "sentiment_score")
    private Double sentimentScore;

    @Column(name = "keywords", columnDefinition = "TEXT")
    private String keywords;

    // Hibernate will map 'createdAt' to 'created_at' automatically
    private LocalDateTime createdAt;

    // Hibernate will map 'updatedAt' to 'updated_at' automatically
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}