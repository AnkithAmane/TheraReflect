package com.example.mentalhealth.service;

import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.PatientRepository;
import com.example.mentalhealth.repository.TherapistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * TheraReflect 2FA Service
 *
 * Generates a 6-digit time-limited OTP and stores it against the user.
 * In production this code should be sent via email (e.g. Spring Mail / SendGrid).
 * For demo / development the code is printed to the console and returned in the
 * redirect flash attribute so it is visible without an email server.
 */
@Service
@RequiredArgsConstructor
public class TwoFactorAuthService {

    private final PatientRepository    patientRepository;
    private final TherapistRepository  therapistRepository;

    private static final int    OTP_LENGTH       = 6;
    private static final int    EXPIRY_MINUTES   = 10;
    private final SecureRandom  random           = new SecureRandom();

    // ------------------------------------------------------------------ //
    //  Generate & store OTP
    // ------------------------------------------------------------------ //

    public String generateAndStoreCodeForPatient(Patient patient) {
        String code = generateCode();
        patient.setTwoFaCode(code);
        patient.setTwoFaCodeExpiry(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        patientRepository.save(patient);
        // TODO: replace with real email dispatch
        System.out.println(">>> [TheraReflect 2FA] OTP for " + patient.getEmail() + " : " + code);
        return code;
    }

    public String generateAndStoreCodeForTherapist(Therapist therapist) {
        String code = generateCode();
        therapist.setTwoFaCode(code);
        therapist.setTwoFaCodeExpiry(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        therapistRepository.save(therapist);
        System.out.println(">>> [TheraReflect 2FA] OTP for " + therapist.getEmail() + " : " + code);
        return code;
    }

    // ------------------------------------------------------------------ //
    //  Verify OTP
    // ------------------------------------------------------------------ //

    public boolean verifyPatientCode(Patient patient, String submittedCode) {
        if (patient.getTwoFaCode() == null || patient.getTwoFaCodeExpiry() == null) return false;
        if (LocalDateTime.now().isAfter(patient.getTwoFaCodeExpiry()))               return false;
        boolean match = patient.getTwoFaCode().equals(submittedCode.trim());
        if (match) {
            // Invalidate after successful use
            patient.setTwoFaCode(null);
            patient.setTwoFaCodeExpiry(null);
            patientRepository.save(patient);
        }
        return match;
    }

    public boolean verifyTherapistCode(Therapist therapist, String submittedCode) {
        if (therapist.getTwoFaCode() == null || therapist.getTwoFaCodeExpiry() == null) return false;
        if (LocalDateTime.now().isAfter(therapist.getTwoFaCodeExpiry()))               return false;
        boolean match = therapist.getTwoFaCode().equals(submittedCode.trim());
        if (match) {
            therapist.setTwoFaCode(null);
            therapist.setTwoFaCodeExpiry(null);
            therapistRepository.save(therapist);
        }
        return match;
    }

    // ------------------------------------------------------------------ //
    //  Helpers
    // ------------------------------------------------------------------ //

    private String generateCode() {
        int code = 100_000 + random.nextInt(900_000);
        return String.valueOf(code);
    }
}
