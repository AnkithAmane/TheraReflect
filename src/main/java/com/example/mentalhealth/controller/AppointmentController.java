package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Appointment;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.MatchRepository;
import com.example.mentalhealth.service.AppointmentService;
import com.example.mentalhealth.service.PatientService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class AppointmentController {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private PatientService patientService;

    // 1. Show List of Appointments
    @GetMapping("/therapist/appointments")
    public String viewAppointments(HttpSession session, Model model) {
        Therapist therapist = (Therapist) session.getAttribute("user");
        if (therapist == null || !"therapist".equals(session.getAttribute("userType"))) {
            return "redirect:/login";
        }

        List<Appointment> appointments = appointmentService.getAppointmentsForTherapist(therapist);
        model.addAttribute("appointments", appointments);
        return "therapist-appointments"; // We will create this HTML next
    }

    // 2. Show the "Book Appointment" Form
    @GetMapping("/therapist/book-appointment")
    public String showBookingForm(HttpSession session, Model model) {
        Therapist therapist = (Therapist) session.getAttribute("user");
        if (therapist == null) return "redirect:/login";

        // Get only the patients currently assigned to this therapist
        List<PatientTherapistMatch> matches = matchRepository.findByTherapistAndStatus(
                therapist, PatientTherapistMatch.MatchStatus.ACCEPTED);

        // Extract the Patient objects from the matches
        List<Patient> myPatients = matches.stream()
                .map(PatientTherapistMatch::getPatient)
                .collect(Collectors.toList());

        model.addAttribute("patients", myPatients);
        return "book-appointment"; // We will create this HTML next
    }

    // 3. Process the Booking
    @PostMapping("/therapist/book-appointment")
    public String bookAppointment(
            @RequestParam("patientId") Long patientId,
            @RequestParam("appointmentTime") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime appointmentTime,
            @RequestParam(value = "meetingLink", required = false) String meetingLink,
            @RequestParam(value = "notes", required = false) String notes,
            HttpSession session) {

        Therapist therapist = (Therapist) session.getAttribute("user");
        if (therapist == null) return "redirect:/login";

        Patient patient = patientService.findById(patientId);

        appointmentService.scheduleAppointment(therapist, patient, appointmentTime, meetingLink, notes);

        return "redirect:/therapist/appointments";
    }
}