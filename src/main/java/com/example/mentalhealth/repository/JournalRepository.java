package com.example.mentalhealth.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.entity.Patient;

@Repository
public interface JournalRepository extends JpaRepository<Journal, Long> {

    // Matches the 'createdAt' field in Journal.java
    List<Journal> findByPatientOrderByCreatedAtDesc(Patient patient);

    List<Journal> findByPatient(Patient patient);

    List<Journal> findByPatientAndDetectedIssuesContaining(Patient patient, String issue);
}