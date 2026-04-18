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

---

## Changes Added – Round 2

### 1. OTP Email (Real Delivery)
- `TwoFactorAuthService.java` now uses `JavaMailSender` (Spring Mail) to send a styled HTML email with the OTP.
- Email is sent **asynchronously** (`@Async`) so the login redirect is instant — no waiting for SMTP.
- `AsyncConfig.java` added to enable `@EnableAsync`.
- `devOtp` flash attribute and yellow dev banner completely removed from `AuthController` and `verify-2fa.html`.
- `pom.xml` updated with `spring-boot-starter-mail` dependency.
- `application.properties` and `application-local.properties` updated with Gmail SMTP config.
- `.env.example` updated with `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`.
- **Setup:** In `application-local.properties`, set `MAIL_USERNAME` to your Gmail and `MAIL_PASSWORD` to a Gmail App Password (generated at myaccount.google.com/apppasswords).

### 2. Database — Update Not Recreate
- `spring.jpa.hibernate.ddl-auto=update` is confirmed in both `application.properties` and `application-local.properties`. Hibernate will **alter** existing tables to add missing columns but will never drop data.

### 3. AI Suggestions — Generated, Not Hardcoded
- Suggestions are now generated by BART using a prompt that includes the actual journal text and the detected clinical category.
- `SUGGESTION_PROMPTS` dictionary defines a prompt template per category; BART fills in the journal text and generates personalised output.
- Response is parsed line-by-line; a safe fallback list is used only if generation produces no parseable output.
- Suggestions are now truly unique per journal entry.

### 4. Model Accuracy — `/metrics` Endpoint
- New `GET /metrics` endpoint returns all numbers needed for the research paper:
  - **RoBERTa GoEmotions**: macro F1=0.46, weighted F1=0.54, top-1 accuracy=58%, top-3 accuracy=83% (Demszky et al. 2020).
  - **BART-large-CNN**: ROUGE-1=44.16, ROUGE-2=21.28, ROUGE-L=40.90 (Lewis et al. 2020).
  - Full citations included in the JSON.
  - **Live validation**: 10 hand-labelled journal sentences are run through the actual pipeline at request time and results returned with per-example correct/incorrect labels and confidence scores.
  - System-level stats: average inference time, pipeline architecture, 2FA security spec, DB config.

### Files Changed (Round 2)
| File | Change |
|------|--------|
| `service/TwoFactorAuthService.java` | Real email via Spring Mail + async |
| `config/AsyncConfig.java` | **NEW** — enables @Async |
| `controller/AuthController.java` | Removed devOtp exposure |
| `templates/verify-2fa.html` | Removed dev OTP banner |
| `ai_service/app.py` | AI-generated suggestions + /metrics endpoint |
| `pom.xml` | + spring-boot-starter-mail |
| `application.properties` | + mail config |
| `application-local.properties` | + mail config with instructions |
| `.env.example` | + MAIL_* variables |
