package com.example.mentalhealth.repository;

import com.example.mentalhealth.entity.JournalEntry;
import com.example.mentalhealth.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {
    // This allows us to fetch all entries for a specific patient,
    // which is the foundation of your 'History' selling point!
    List<JournalEntry> findByPatientOrderByCreatedAtDesc(Patient patient);
}