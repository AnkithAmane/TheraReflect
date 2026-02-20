package com.example.mentalhealth.repository;

import com.example.mentalhealth.entity.Appointment;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // Find all appointments for a specific therapist (ordered by time)
    List<Appointment> findByTherapistOrderByAppointmentTimeAsc(Therapist therapist);

    // Find all appointments for a specific patient
    List<Appointment> findByPatientOrderByAppointmentTimeAsc(Patient patient);
}