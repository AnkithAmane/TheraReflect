package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Appointment;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.repository.MatchRepository;
import com.example.mentalhealth.service.AppointmentService;
import com.example.mentalhealth.service.PatientService;
import com.example.mentalhealth.service.TherapistService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;

import java.util.List;

@Controller
@RequestMapping("/patient")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;
    private final TherapistService therapistService;
    private final MatchRepository matchRepository;
    private final AppointmentService appointmentService;

    @PostMapping("/api/create")
    @ResponseBody
    public Patient createPatient(@RequestBody Patient patient) {
        return patientService.savePatient(patient);
    }

    // --- BROWSE THERAPISTS (With Switch/Connect Logic) ---
    @GetMapping("/browse-therapists")
    public String browseTherapists(Model model, HttpSession session) {
        Patient patient = (Patient) session.getAttribute("user");

        if (patient == null) return "redirect:/login";

        List<Therapist> therapists = therapistService.findAll();
        model.addAttribute("therapists", therapists);

        // Check if patient has an active therapist (to toggle buttons in the view)
        Therapist activeTherapist = patientService.getConnectedTherapist(patient);
        model.addAttribute("activeTherapist", activeTherapist);

        return "therapist-list";
    }

    // --- CONNECTION REQUEST ---
    @PostMapping("/request-connection")
    public String requestConnection(@RequestParam("therapistId") Long therapistId,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {

        Patient patient = (Patient) session.getAttribute("user");
        if (patient == null) return "redirect:/login";

        // Check if already connected?
        if (patientService.getConnectedTherapist(patient) != null) {
            redirectAttributes.addFlashAttribute("error", "You already have a therapist! Please switch or exit first.");
            return "redirect:/patient/dashboard";
        }

        Therapist therapist = therapistService.findById(therapistId);

        PatientTherapistMatch match = new PatientTherapistMatch();
        match.setPatient(patient);
        match.setTherapist(therapist);
        match.setStatus(PatientTherapistMatch.MatchStatus.PENDING);
        matchRepository.save(match);

        redirectAttributes.addFlashAttribute("success", "Request sent to " + therapist.getName() + "!");
        return "redirect:/patient/dashboard";
    }

    @GetMapping("/appointments")
    public String viewMyAppointments(HttpSession session, Model model) {
        Patient patient = (Patient) session.getAttribute("user");
        if (patient == null) return "redirect:/login";

        List<Appointment> myAppointments = appointmentService.getAppointmentsForPatient(patient);
        model.addAttribute("appointments", myAppointments);

        return "patient-appointments";
    }

    // --- SAFE EXIT (Action) ---
    @PostMapping("/safe-exit")
    public String safeExit(HttpSession session, RedirectAttributes redirectAttributes) {
        Patient patient = (Patient) session.getAttribute("user");
        if (patient == null) return "redirect:/login";

        patientService.dischargeTherapist(patient);

        redirectAttributes.addFlashAttribute("success", "You have successfully exited therapy. Journal access revoked.");
        return "redirect:/patient/dashboard";
    }

    // --- SWITCH THERAPIST (Action) ---
    @PostMapping("/switch-therapist")
    public String switchTherapist(@RequestParam("newTherapistId") Long newTherapistId,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        Patient patient = (Patient) session.getAttribute("user");
        if (patient == null) return "redirect:/login";

        patientService.switchTherapist(patient, newTherapistId);

        redirectAttributes.addFlashAttribute("success", "Old connection closed. New request sent!");
        return "redirect:/patient/dashboard";
    }
}