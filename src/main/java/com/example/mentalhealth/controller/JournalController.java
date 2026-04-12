package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.service.JournalService;
import com.example.mentalhealth.service.PatientService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import jakarta.servlet.http.HttpSession;

import java.util.List;

@Controller
@RequestMapping("/journal")
@RequiredArgsConstructor
public class JournalController {

    private final JournalService  journalService;
    private final PatientService  patientService;

    @GetMapping
    public String showJournalPage() {
        return "patient-journal";
    }

    @PostMapping("/save")
    @ResponseBody
    public Journal saveEntry(@RequestBody Journal entry, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return null;

        Patient loggedInPatient = patientService.findById(userId);
        if (loggedInPatient == null) return null;

        return journalService.createJournal(
                loggedInPatient,
                entry.getContent(),
                entry.getMoodScore()
        );
    }

    @GetMapping("/history")
    public String showHistoryPage(Model model, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId != null) {
            Patient loggedInPatient = patientService.findById(userId);
            if (loggedInPatient != null) {
                List<Journal> history = journalService.getJournalsByPatient(loggedInPatient);
                model.addAttribute("entries", history);
            }
        }
        return "journal-history";
    }
}
