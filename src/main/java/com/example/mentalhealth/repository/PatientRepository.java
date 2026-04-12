package com.example.mentalhealth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.mentalhealth.entity.Patient;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @Modifying
    @Query("UPDATE Patient p SET p.twoFaCode = NULL, p.twoFaCodeExpiry = NULL WHERE p.twoFaCodeExpiry < :now")
    int clearExpiredOtps(@Param("now") java.time.LocalDateTime now);


    Optional<Patient> findByEmail(String email);

    boolean existsByEmail(String email);
}
