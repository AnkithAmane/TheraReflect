package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Appointment;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.MatchRepository;
import com.example.mentalhealth.service.AppointmentService;
import com.example.mentalhealth.service.PatientService;
import com.example.mentalhealth.service.TherapistService;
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

    @Autowired private AppointmentService appointmentService;
    @Autowired private MatchRepository    matchRepository;
    @Autowired private PatientService     patientService;
    @Autowired private TherapistService   therapistService;

    // Helper — load therapist from session
    private Therapist getTherapistFromSession(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null || !"therapist".equals(session.getAttribute("userType"))) return null;
        return therapistService.findById(userId);
    }

    @GetMapping("/therapist/appointments")
    public String viewAppointments(HttpSession session, Model model) {
        Therapist therapist = getTherapistFromSession(session);
        if (therapist == null) return "redirect:/login";

        List<Appointment> appointments = appointmentService.getAppointmentsForTherapist(therapist);
        model.addAttribute("appointments", appointments);
        return "therapist-appointments";
    }

    @GetMapping("/therapist/book-appointment")
    public String showBookingForm(HttpSession session, Model model) {
        Therapist therapist = getTherapistFromSession(session);
        if (therapist == null) return "redirect:/login";

        List<PatientTherapistMatch> matches = matchRepository.findByTherapistAndStatus(
                therapist, PatientTherapistMatch.MatchStatus.ACCEPTED);

        List<Patient> myPatients = matches.stream()
                .map(PatientTherapistMatch::getPatient)
                .collect(Collectors.toList());

        model.addAttribute("patients", myPatients);
        return "book-appointment";
    }

    @PostMapping("/therapist/book-appointment")
    public String bookAppointment(
            @RequestParam("patientId") Long patientId,
            @RequestParam("appointmentTime") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime appointmentTime,
            @RequestParam(value = "meetingLink", required = false) String meetingLink,
            @RequestParam(value = "notes", required = false) String notes,
            HttpSession session) {

        Therapist therapist = getTherapistFromSession(session);
        if (therapist == null) return "redirect:/login";

        Patient patient = patientService.findById(patientId);
        appointmentService.scheduleAppointment(therapist, patient, appointmentTime, meetingLink, notes);

        return "redirect:/therapist/appointments";
    }
}
