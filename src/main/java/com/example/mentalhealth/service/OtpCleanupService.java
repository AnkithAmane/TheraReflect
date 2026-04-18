package com.example.mentalhealth.service;

import com.example.mentalhealth.repository.PatientRepository;
import com.example.mentalhealth.repository.TherapistRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Scheduled job that nulls out expired OTP codes so they don't
 * accumulate as dead data in the patient / therapist tables.
 * Runs every 15 minutes.
 */
@Slf4j
@Service
@EnableScheduling
@RequiredArgsConstructor
public class OtpCleanupService {

    private final PatientRepository   patientRepository;
    private final TherapistRepository therapistRepository;

    @Scheduled(fixedDelay = 15 * 60 * 1000) // every 15 minutes
    @Transactional
    public void clearExpiredOtps() {
        LocalDateTime now = LocalDateTime.now();

        int patientCount = patientRepository.clearExpiredOtps(now);
        int therapistCount = therapistRepository.clearExpiredOtps(now);

        if (patientCount + therapistCount > 0) {
            log.info("[OTP Cleanup] Cleared {} expired patient OTPs, {} therapist OTPs",
                     patientCount, therapistCount);
        }
    }
}
