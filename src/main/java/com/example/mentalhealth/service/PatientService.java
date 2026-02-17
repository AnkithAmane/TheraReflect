package com.example.mentalhealth.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.MatchRepository;
import com.example.mentalhealth.repository.PatientRepository;
import com.example.mentalhealth.repository.TherapistRepository;
import com.example.mentalhealth.util.PasswordUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PatientService {

    // Final fields ensure robust dependency injection (No more NullPointerExceptions)
    private final PatientRepository patientRepository;
    private final MatchRepository matchRepository;
    private final TherapistRepository therapistRepository;

    // --- STANDARD METHODS ---
    public Patient savePatient(Patient patient) {
        patient.setPassword(PasswordUtil.hashPassword(patient.getPassword()));
        return patientRepository.save(patient);
    }

    public Patient findById(Long id) {
        return patientRepository.findById(id).orElse(null);
    }

    public List<Patient> getAllPatients() {
        return patientRepository.findAll();
    }

    public Optional<Patient> findByEmail(String email) {
        return patientRepository.findByEmail(email);
    }

    public boolean existsByEmail(String email) {
        return patientRepository.existsByEmail(email);
    }

    public boolean authenticatePatient(String email, String password) {
        Optional<Patient> patient = findByEmail(email);
        return patient.isPresent() && PasswordUtil.checkPassword(password, patient.get().getPassword());
    }

    // --- EXIT & SWITCH STRATEGY (The New Logic) ---

    /**
     * Finds the currently connected therapist for a patient.
     * Returns NULL if no active connection exists.
     */
    public Therapist getConnectedTherapist(Patient patient) {
        List<PatientTherapistMatch> matches = matchRepository.findByPatientAndStatus(
                patient,
                PatientTherapistMatch.MatchStatus.ACCEPTED
        );
        if (matches.isEmpty()) {
            return null;
        }
        return matches.get(0).getTherapist();
    }

    /**
     * SAFE EXIT: Cuts ties with the current therapist.
     * The match status changes to COMPLETED, removing the patient from the therapist's view.
     */
    @Transactional
    public void dischargeTherapist(Patient patient) {
        List<PatientTherapistMatch> activeMatches = matchRepository.findByPatientAndStatus(
                patient,
                PatientTherapistMatch.MatchStatus.ACCEPTED
        );

        for (PatientTherapistMatch match : activeMatches) {
            match.setStatus(PatientTherapistMatch.MatchStatus.COMPLETED); // Access Revoked
            matchRepository.save(match);
        }
    }

    /**
     * SWITCH: Performs a Safe Exit, then immediately requests a new therapist.
     */
    @Transactional
    public void switchTherapist(Patient patient, Long newTherapistId) {
        // 1. Cut old ties
        dischargeTherapist(patient);

        // 2. create new connection
        Therapist newTherapist = therapistRepository.findById(newTherapistId).orElse(null);
        if (newTherapist != null) {
            PatientTherapistMatch newMatch = new PatientTherapistMatch();
            newMatch.setPatient(patient);
            newMatch.setTherapist(newTherapist);
            newMatch.setStatus(PatientTherapistMatch.MatchStatus.PENDING);
            newMatch.setSessionCount(0);

            matchRepository.save(newMatch);
        }
    }
}