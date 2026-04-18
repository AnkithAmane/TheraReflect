package com.example.mentalhealth.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.repository.JournalRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class JournalService {

    @Autowired
    private JournalRepository journalRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RestTemplate restTemplate;

    private static final String AI_SERVICE_URL = "http://127.0.0.1:5000/analyze";

    /**
     * Creates and saves a journal entry, calling the AI service for analysis.
     */
    public Journal createJournal(Patient patient, String content, Integer moodScore) {
        Journal journal = new Journal();
        journal.setPatient(patient);
        journal.setContent(content);
        journal.setMoodScore(moodScore);
        journal.setCreatedAt(LocalDateTime.now());
        performAIAnalysis(journal);
        return journalRepository.save(journal);
    }

    public List<Journal> getJournalsByPatient(Patient patient) {
        return journalRepository.findByPatientOrderByCreatedAtDesc(patient);
    }

    public List<Journal> getRecentJournals(Patient patient, int limit) {
        return journalRepository.findByPatientOrderByCreatedAtDesc(patient)
                .stream().limit(limit).toList();
    }

    private void performAIAnalysis(Journal journal) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("text", journal.getContent());
            String jsonRequest = objectMapper.writeValueAsString(requestBody);
            HttpEntity<String> entity = new HttpEntity<>(jsonRequest, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(AI_SERVICE_URL, entity, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());

                String mainDiagnosis = root.path("diagnosis").asText();
                String breakdown     = root.path("breakdown").asText();
                String summary       = root.path("summary").asText();

                // Store breakdown as detected issues (e.g. "Sadness (Depression) 62%")
                if (breakdown != null && !breakdown.isEmpty()) {
                    journal.setDetectedIssues(breakdown);
                } else {
                    journal.setDetectedIssues(
                        objectMapper.writeValueAsString(Collections.singletonList(mainDiagnosis)));
                }

                journal.setAiAnalysis(summary);

                // Sentiment score for UI colour coding
                switch (mainDiagnosis.toLowerCase()) {
                    case "positive", "joy" -> journal.setSentimentScore(0.8);
                    case "stress"          -> journal.setSentimentScore(-0.2);
                    default                -> journal.setSentimentScore(-0.8);
                }

                // Keywords for legacy UI elements
                journal.setKeywords(
                    objectMapper.writeValueAsString(Arrays.asList(mainDiagnosis, "AI Analyzed")));
            }

        } catch (Exception e) {
            System.err.println("AI Service failed: " + e.getMessage() + " – falling back to mock analysis.");
            performMockAIAnalysis(journal);
        }
    }

    /** Fallback when Python AI service is offline. */
    private void performMockAIAnalysis(Journal journal) {
        String content = journal.getContent().toLowerCase();
        List<String> issues;
        double score;

        if (content.contains("sad") || content.contains("depress") || content.contains("hopeless")) {
            issues = Arrays.asList("Sadness (Depression) 75%");
            score  = -0.8;
        } else if (content.contains("anxious") || content.contains("worry") || content.contains("stress")) {
            issues = Arrays.asList("Nervousness (Anxiety) 70%");
            score  = -0.6;
        } else if (content.contains("happy") || content.contains("good") || content.contains("great")) {
            issues = Arrays.asList("Joy (Positive) 80%");
            score  = 0.8;
        } else {
            issues = Arrays.asList("Neutral (General Observation) 55%");
            score  = -0.1;
        }

        try {
            journal.setDetectedIssues(String.join(", ", issues));
            journal.setKeywords(objectMapper.writeValueAsString(Arrays.asList("Manual Analysis")));
        } catch (JsonProcessingException ex) {
            ex.printStackTrace();
        }

        journal.setSentimentScore(score);
        journal.setAiAnalysis(
            "AI service is temporarily unavailable. Based on keyword analysis: " + issues.get(0) +
            " detected. Please try again later for a full AI-powered analysis.");
    }
}
