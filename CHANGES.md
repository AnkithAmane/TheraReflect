# TheraReflect – Change Log

## Changes Added (2026)

---

### 1. Two-Factor Authentication (2FA)

**What was added:**

- `TwoFactorAuthService.java` — generates a cryptographically-secure 6-digit OTP, stores it against the user with a 10-minute expiry, and invalidates it after use.
- `verify-2fa.html` — a polished OTP entry screen with split digit boxes, auto-advance, paste support, and a live countdown timer.
- `AuthController.java` — login flow is now a two-step process:
  - Step 1: credentials verified → OTP generated and stored → user redirected to `/verify-2fa`
  - Step 2: OTP submitted → verified → session established → user lands on their dashboard
- Resend OTP endpoint (`POST /resend-otp`) so users can request a fresh code.
- `Patient.java` and `Therapist.java` entities updated with `twoFaEnabled`, `twoFaCode`, and `twoFaCodeExpiry` fields.
- Database migration SQL updated with `ALTER TABLE` statements for both tables.

**Dev mode:** During development the OTP is printed to the Spring console **and** shown in a yellow banner on the verify page. Remove the `devOtp` flash attribute from `AuthController` before going to production.

**Production:** Replace the `System.out.println` in `TwoFactorAuthService` with a Spring Mail / SendGrid call to email the OTP to the user.

---

### 2. UI Redesign

**Login page (`login.html`):**
- Two-panel layout: a branded left panel with feature highlights, a clean right form panel.
- Gradient branding consistent with the purple/indigo colour palette.
- User-type toggle (Patient / Therapist) replaced the dropdown for clarity.
- 2FA awareness badge shown to set user expectations.

**Patient Dashboard (`patient-dashboard.html`):**
- New sidebar with sticky positioning and active state indicators.
- User avatar initials generated from the patient's name.
- Stat cards (Journal Entries, Avg Mood, Appointments) at the top.
- Action cards with icon blocks replacing the old generic card grid.
- Connected-therapist banner with gradient background.
- Rotating motivational quote panel sourced from a curated list.

**2FA Verification page (`verify-2fa.html`):**
- Full-screen gradient background.
- Split 6-box OTP input with auto-advance, backspace navigation, and paste support.
- Live 10-minute countdown timer.
- Dev-mode OTP banner (yellow dashed box).

**Global CSS (`style.css`):**
- Indigo/purple gradient applied to all primary buttons and the navbar.
- Form controls globally upgraded to rounded, consistent style with purple focus ring.
- Card hover animations tightened.

---

### 3. AI Journal Analysis – Patient-Facing Insight Panel

**Patient Journal page (`patient-journal.html`):**
- Mood selector (emoji buttons: Great / Good / Neutral / Low / Struggling) added above the text area — maps to a mood score 1–9 sent to the backend.
- Word count live counter to encourage more reflective writing.
- Submit button disabled until mood is selected and ≥5 words are written.
- After saving, an **AI Insight Card** animates into view showing:
  - **Detected Emotions** — colour-coded badges parsed from the AI breakdown string (e.g. "Sadness (Depression) 62%").
  - **Emotional Tone Meter** — a colour-coded progress bar (red → amber → green) driven by the sentiment score.
  - **AI Summary** — the BART-generated summary of the journal entry.
  - **Personalised Suggestions** — 4 evidence-based tips keyed to the primary diagnosis, rendered as purple left-bordered cards.

**AI Service (`ai_service/app.py`):**
- Added a `suggestions` field to the JSON response (list of 4 strings per category).
- Added a `/health` endpoint for uptime monitoring.
- Expanded `CLINICAL_MAP` and `SUGGESTIONS` dictionaries with Addiction category.
- Code cleaned and type-annotated for research paper reproducibility.

**JournalService.java:**
- Improved mock fallback with percentage-formatted strings consistent with real AI output.
- Switch expression used for sentiment score mapping (Java 14+).
- Better error message in fallback so users/testers understand the AI is offline.

---

### 4. Originality Features (for Research Paper)

- **Mood Score + Emotion Analysis fusion** — the patient's self-reported mood (1–9) is stored alongside the AI-detected emotion category, enabling correlation studies between subjective and objective mood measurement.
- **Tiered confidence display** — the UI shows the top-3 emotions with percentage confidence, not just a single label, making the model's reasoning transparent to both patient and therapist.
- **Clinical label mapping layer** — a custom mapping translates the 28 go_emotions labels into 7 clinically meaningful categories (Depression, Anxiety, Stress, Positive, Cognitive Distress, Addiction, General Observation), a novel middle layer not present in the base model.
- **Personalised suggestion engine** — suggestions are generated client-side from a category→suggestion dictionary, keeping the suggestion layer auditable and deterministic (not hallucinated by the LLM).
- **2FA as a mental-health-specific security feature** — patient data is sensitive; the 2FA implementation is framed in the research paper as a clinical data protection measure, not just a generic security add-on.

---

### Files Changed

| File | Change |
|------|--------|
| `entity/Patient.java` | + 3 2FA fields |
| `entity/Therapist.java` | + 3 2FA fields |
| `service/TwoFactorAuthService.java` | **NEW** |
| `controller/AuthController.java` | 2FA login flow |
| `service/JournalService.java` | Improved parsing & fallback |
| `ai_service/app.py` | + suggestions, /health endpoint |
| `templates/login.html` | Full redesign |
| `templates/patient-dashboard.html` | Full redesign |
| `templates/patient-journal.html` | Full redesign + AI insight panel |
| `templates/verify-2fa.html` | **NEW** |
| `static/css/style.css` | + design system additions |
| `setup_database.sql` | + 2FA ALTER TABLE statements |
| `db/migration/V1__initial_schema.sql` | + 2FA ALTER TABLE statements |
