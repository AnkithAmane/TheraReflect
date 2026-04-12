package com.example.mentalhealth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.mentalhealth.entity.Therapist;

public interface TherapistRepository extends JpaRepository<Therapist, Long> {

    @Modifying
    @Query("UPDATE Therapist t SET t.twoFaCode = NULL, t.twoFaCodeExpiry = NULL WHERE t.twoFaCodeExpiry < :now")
    int clearExpiredOtps(@Param("now") java.time.LocalDateTime now);


    // Find therapists by availability status
    List<Therapist> findByIsAvailable(boolean isAvailable);

    // Find therapist by email
    Optional<Therapist> findByEmail(String email);

    // Find therapists by specialty
    List<Therapist> findBySpecialtyContainingIgnoreCase(String specialty);

    // Check if therapist exists by email
    boolean existsByEmail(String email);
}
