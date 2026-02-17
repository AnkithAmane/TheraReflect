package com.example.mentalhealth.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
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

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    // The URL of your running Python AI Service
    private static final String AI_SERVICE_URL = "http://127.0.0.1:5000/analyze";

    /**
     * Creates a new journal entry with REAL AI analysis
     */
    public Journal createJournal(Patient patient, String content, Integer moodScore) {
        Journal journal = new Journal();
        journal.setPatient(patient);
        journal.setContent(content);
        journal.setMoodScore(moodScore);
        journal.setCreatedAt(LocalDateTime.now());

        // Call the Python AI Service
        performAIAnalysis(journal);

        return journalRepository.save(journal);
    }

    /**
     * Get all journals for a patient
     */
    public List<Journal> getJournalsByPatient(Patient patient) {
        return journalRepository.findByPatientOrderByCreatedAtDesc(patient);
    }

    /**
     * Get recent journals for AI analysis
     */
    public List<Journal> getRecentJournals(Patient patient, int limit) {
        return journalRepository.findByPatientOrderByCreatedAtDesc(patient)
                .stream().limit(limit).toList();
    }

    /**
     * Connects to Python Flask API to get Diagnosis and Summary
     */
    private void performAIAnalysis(Journal journal) {
        try {
            // 1. Prepare the JSON Payload: {"text": "I feel sad..."}
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("text", journal.getContent());
            String jsonRequest = objectMapper.writeValueAsString(requestBody);

            HttpEntity<String> entity = new HttpEntity<>(jsonRequest, headers);

            // 2. Send POST request to http://127.0.0.1:5000/analyze
            ResponseEntity<String> response = restTemplate.postForEntity(AI_SERVICE_URL, entity, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                // 3. Parse the JSON Response
                JsonNode root = objectMapper.readTree(response.getBody());

                // Get the main label for logic (e.g., "Anxiety")
                String mainDiagnosis = root.path("diagnosis").asText();

                // Get the nicely formatted breakdown string (e.g., "Anxiety (45%), Depression (30%)")
                String breakdown = root.path("breakdown").asText();

                // Get the longer summary
                String summary = root.path("summary").asText();

                // 4. Save to Journal Entity
                // We save the 'breakdown' string directly so the UI displays the percentages
                if (breakdown != null && !breakdown.isEmpty()) {
                    journal.setDetectedIssues(breakdown);
                } else {
                    // Fallback to old behavior if breakdown is missing
                    journal.setDetectedIssues(objectMapper.writeValueAsString(Collections.singletonList(mainDiagnosis)));
                }

                // Save the AI Summary
                journal.setAiAnalysis(summary);

                // Set a simple Sentiment Score based on diagnosis for the UI color
                if (mainDiagnosis.equalsIgnoreCase("Positive") || mainDiagnosis.equalsIgnoreCase("Joy")) {
                    journal.setSentimentScore(0.8);
                } else if (mainDiagnosis.equalsIgnoreCase("Stress")) {
                    journal.setSentimentScore(-0.2);
                } else {
                    journal.setSentimentScore(-0.8); // Depression/Anxiety
                }

                // Add default keywords for the UI
                journal.setKeywords(objectMapper.writeValueAsString(Arrays.asList(mainDiagnosis, "AI Analyzed")));
            }

        } catch (Exception e) {
            System.err.println("AI Service Failed: " + e.getMessage());
            // Fallback to Mock if Python is down (Safety net for presentation)
            performMockAIAnalysis(journal);
        }
    }

    /**
     * Fallback method in case Python service is offline
     */
    private void performMockAIAnalysis(Journal journal) {
        String content = journal.getContent().toLowerCase();
        List<String> detectedIssues = Arrays.asList("General Distress");
        double sentimentScore = -0.1;

        if (content.contains("sad") || content.contains("depressed")) {
            detectedIssues = Arrays.asList("Depression");
            sentimentScore = -0.8;
        } else if (content.contains("anxious") || content.contains("worry")) {
            detectedIssues = Arrays.asList("Anxiety");
            sentimentScore = -0.6;
        } else if (content.contains("happy") || content.contains("good")) {
            detectedIssues = Arrays.asList("Positive");
            sentimentScore = 0.8;
        }

        try {
            journal.setDetectedIssues(objectMapper.writeValueAsString(detectedIssues));
            journal.setKeywords(objectMapper.writeValueAsString(Arrays.asList("Manual Analysis")));
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }

        journal.setSentimentScore(sentimentScore);
        journal.setAiAnalysis("AI Service Unavailable. Manual analysis: Patient mentions " + detectedIssues.get(0));
    }
}