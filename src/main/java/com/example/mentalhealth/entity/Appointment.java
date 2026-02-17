package com.example.mentalhealth.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne
    @JoinColumn(name = "therapist_id", nullable = false)
    private Therapist therapist;

    @Column(nullable = false)
    private LocalDateTime appointmentTime;

    // Status: "SCHEDULED", "COMPLETED", "CANCELLED"
    private String status;

    // Optional: For Zoom/Meet links
    private String meetingLink;

    // Optional: Topic or notes for the meeting
    @Column(columnDefinition = "TEXT")
    private String notes;
}