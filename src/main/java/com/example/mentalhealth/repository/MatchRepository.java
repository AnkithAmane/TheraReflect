package com.example.mentalhealth.repository;

import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.entity.Therapist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchRepository extends JpaRepository<PatientTherapistMatch, Long> {

    List<PatientTherapistMatch> findByPatient(Patient patient);

    // Helps therapist see pending requests
    List<PatientTherapistMatch> findByTherapistAndStatus(
            Therapist therapist,
            PatientTherapistMatch.MatchStatus status
    );

    // NEW: Helps us find the CURRENT active doctor for a patient
    List<PatientTherapistMatch> findByPatientAndStatus(
            Patient patient,
            PatientTherapistMatch.MatchStatus status
    );
}