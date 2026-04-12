package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.repository.JournalRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.mentalhealth.dto.LoginRequest;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.entity.PatientTherapistMatch;
import com.example.mentalhealth.repository.MatchRepository;
import com.example.mentalhealth.service.PatientService;
import com.example.mentalhealth.service.TherapistService;
import com.example.mentalhealth.service.TwoFactorAuthService;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final PatientService        patientService;
    private final TherapistService      therapistService;
    private final MatchRepository       matchRepository;
    private final JournalRepository     journalRepository;
    private final TwoFactorAuthService  twoFactorAuthService;

    @GetMapping("/")
    public String home() { return "index"; }

    @GetMapping("/signup")
    public String showSignupPage(Model model) {
        model.addAttribute("patient",   new Patient());
        model.addAttribute("therapist", new Therapist());
        return "signup";
    }

    @PostMapping("/signup/patient")
    public String signupPatient(@Valid @ModelAttribute Patient patient,
                                BindingResult result,
                                RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) return "signup";
        if (patientService.existsByEmail(patient.getEmail())) {
            redirectAttributes.addFlashAttribute("error", "Email already exists!");
            return "redirect:/signup";
        }
        patientService.savePatient(patient);
        redirectAttributes.addFlashAttribute("success", "Patient registered successfully! Please login.");
        return "redirect:/login";
    }

    @PostMapping("/signup/therapist")
    public String signupTherapist(@Valid @ModelAttribute Therapist therapist,
                                  BindingResult result,
                                  RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) return "signup";
        if (therapistService.existsByEmail(therapist.getEmail())) {
            redirectAttributes.addFlashAttribute("error", "Email already exists!");
            return "redirect:/signup";
        }
        therapistService.saveTherapist(therapist);
        redirectAttributes.addFlashAttribute("success", "Therapist registered successfully! Please login.");
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String showLoginPage(Model model) {
        model.addAttribute("loginRequest", new LoginRequest());
        return "login";
    }

    @PostMapping("/login")
    public String login(@Valid @ModelAttribute LoginRequest loginRequest,
                        BindingResult result,
                        HttpSession session,
                        RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) return "login";

        String email    = loginRequest.getEmail();
        String password = loginRequest.getPassword();
        String userType = loginRequest.getUserType();

        if ("patient".equals(userType)) {
            if (patientService.authenticatePatient(email, password)) {
                Patient patient = patientService.findByEmail(email).get();
                String otp = twoFactorAuthService.generateAndStoreCodeForPatient(patient);
                session.setAttribute("pending2faUserId",   patient.getId());
                session.setAttribute("pending2faUserType", "patient");
                redirectAttributes.addFlashAttribute("otpSent", true);
                return "redirect:/verify-2fa";
            }
        } else if ("therapist".equals(userType)) {
            if (therapistService.authenticateTherapist(email, password)) {
                Therapist therapist = therapistService.findByEmail(email).get();
                String otp = twoFactorAuthService.generateAndStoreCodeForTherapist(therapist);
                session.setAttribute("pending2faUserId",   therapist.getId());
                session.setAttribute("pending2faUserType", "therapist");
                redirectAttributes.addFlashAttribute("otpSent", true);
                return "redirect:/verify-2fa";
            }
        }
        redirectAttributes.addFlashAttribute("error", "Invalid email or password!");
        return "redirect:/login";
    }

    @GetMapping("/verify-2fa")
    public String show2faPage(HttpSession session) {
        if (session.getAttribute("pending2faUserId") == null) return "redirect:/login";
        return "verify-2fa";
    }

    @PostMapping("/verify-2fa")
    public String verify2fa(@RequestParam("otp") String otp,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        Long   userId   = (Long)   session.getAttribute("pending2faUserId");
        String userType = (String) session.getAttribute("pending2faUserType");
        if (userId == null || userType == null) return "redirect:/login";

        if ("patient".equals(userType)) {
            Patient patient = patientService.findById(userId);
            if (patient != null && twoFactorAuthService.verifyPatientCode(patient, otp)) {
                session.removeAttribute("pending2faUserId");
                session.removeAttribute("pending2faUserType");
                // Store only the ID, not the full entity (avoids stale session + memory leak)
                session.setAttribute("userId",   patient.getId());
                session.setAttribute("userType", "patient");
                return "redirect:/patient/dashboard";
            }
        } else if ("therapist".equals(userType)) {
            Therapist therapist = therapistService.findById(userId);
            if (therapist != null && twoFactorAuthService.verifyTherapistCode(therapist, otp)) {
                session.removeAttribute("pending2faUserId");
                session.removeAttribute("pending2faUserType");
                // Store only the ID, not the full entity (avoids stale session + memory leak)
                session.setAttribute("userId",   therapist.getId());
                session.setAttribute("userType", "therapist");
                return "redirect:/therapist/dashboard";
            }
        }
        redirectAttributes.addFlashAttribute("error", "Invalid or expired code. Please try again.");
        return "redirect:/verify-2fa";
    }

    @PostMapping("/resend-otp")
    public String resendOtp(HttpSession session, RedirectAttributes redirectAttributes) {
        Long   userId   = (Long)   session.getAttribute("pending2faUserId");
        String userType = (String) session.getAttribute("pending2faUserType");
        if (userId == null) return "redirect:/login";
        if ("patient".equals(userType)) {
            Patient patient = patientService.findById(userId);
            String otp = twoFactorAuthService.generateAndStoreCodeForPatient(patient);
            redirectAttributes.addFlashAttribute("otpSent", true);
            redirectAttributes.addFlashAttribute("devOtp", otp);
        } else if ("therapist".equals(userType)) {
            Therapist therapist = therapistService.findById(userId);
            String otp = twoFactorAuthService.generateAndStoreCodeForTherapist(therapist);
            redirectAttributes.addFlashAttribute("otpSent", true);
            redirectAttributes.addFlashAttribute("devOtp", otp);
        }
        return "redirect:/verify-2fa";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    @GetMapping("/patient/dashboard")
    public String patientDashboard(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null || !"patient".equals(session.getAttribute("userType")))
            return "redirect:/login";
        Patient patient = patientService.findById(userId);
        if (patient == null) return "redirect:/login";
        Therapist activeTherapist = patientService.getConnectedTherapist(patient);
        model.addAttribute("connectedTherapist", activeTherapist);
        model.addAttribute("patient", patient);
        return "patient-dashboard";
    }

    @GetMapping("/therapist/dashboard")
    public String therapistDashboard(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null || !"therapist".equals(session.getAttribute("userType")))
            return "redirect:/login";
        Therapist therapist = therapistService.findById(userId);
        if (therapist == null) return "redirect:/login";
        List<PatientTherapistMatch> pendingRequests = matchRepository.findByTherapistAndStatus(
                therapist, PatientTherapistMatch.MatchStatus.PENDING);
        model.addAttribute("therapist", therapist);
        model.addAttribute("requests",  pendingRequests);
        return "therapist-dashboard";
    }

    @PostMapping("/therapist/accept-patient")
    public String acceptPatient(@RequestParam("matchId") Long matchId, RedirectAttributes redirectAttributes) {
        PatientTherapistMatch match = matchRepository.findById(matchId).orElse(null);
        if (match != null) {
            match.setStatus(PatientTherapistMatch.MatchStatus.ACCEPTED);
            matchRepository.save(match);
            redirectAttributes.addFlashAttribute("success", "You have accepted the patient!");
        }
        return "redirect:/therapist/dashboard";
    }

    @GetMapping("/therapist/my-patients")
    public String myPatients(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null || !"therapist".equals(session.getAttribute("userType")))
            return "redirect:/login";
        Therapist therapist = therapistService.findById(userId);
        if (therapist == null) return "redirect:/login";
        List<PatientTherapistMatch> activeMatches = matchRepository.findByTherapistAndStatus(
                therapist, PatientTherapistMatch.MatchStatus.ACCEPTED);
        model.addAttribute("matches",   activeMatches);
        model.addAttribute("therapist", therapist);
        return "my-patients";
    }

    @GetMapping("/therapist/view-journals/{patientId}")
    public String viewPatientJournals(@PathVariable("patientId") Long patientId,
                                      HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        Therapist therapist = therapistService.findById(userId != null ? userId : -1L);
        if (therapist == null || !"therapist".equals(session.getAttribute("userType")))
            return "redirect:/login";
        Patient patient = patientService.findById(patientId);
        if (patient == null) return "redirect:/therapist/my-patients";
        List<Journal> journals = journalRepository.findByPatientOrderByCreatedAtDesc(patient);
        model.addAttribute("patient",  patient);
        model.addAttribute("journals", journals);
        return "patient-journals-view";
    }
}
