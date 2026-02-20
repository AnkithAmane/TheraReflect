package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.service.JournalService;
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

    // FIX 1: We inject the SERVICE, not the Repository
    private final JournalService journalService;

    @GetMapping
    public String showJournalPage() {
        return "patient-journal";
    }

    @PostMapping("/save")
    @ResponseBody
    public Journal saveEntry(@RequestBody Journal entry, HttpSession session) {
        Patient loggedInPatient = (Patient) session.getAttribute("user");

        if (loggedInPatient != null) {
            // FIX 2: We call the SERVICE method.
            // This triggers 'performAIAnalysis' -> calls Python -> gets Summary -> saves to DB
            return journalService.createJournal(
                    loggedInPatient,
                    entry.getContent(),
                    entry.getMoodScore()
            );
        }
        return null;
    }

    @GetMapping("/history")
    public String showHistoryPage(Model model, HttpSession session) {
        Patient loggedInPatient = (Patient) session.getAttribute("user");

        if (loggedInPatient != null) {
            // FIX 3: Use service here too for consistency
            List<Journal> history = journalService.getJournalsByPatient(loggedInPatient);
            model.addAttribute("entries", history);
        }

        return "journal-history";
    }
}