package com.example.mentalhealth.service;

import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.PatientRepository;
import com.example.mentalhealth.repository.TherapistRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwoFactorAuthService {

    private final PatientRepository   patientRepository;
    private final TherapistRepository therapistRepository;
    private final JavaMailSender      mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Value("${therareflect.app.name:TheraReflect}")
    private String appName;

    @Value("${therareflect.otp.expiry-minutes:10}")
    private int expiryMinutes;

    private final SecureRandom random = new SecureRandom();

    // ------------------------------------------------------------------ //
    //  Generate, store & email OTP — Patient
    // ------------------------------------------------------------------ //

    public String generateAndStoreCodeForPatient(Patient patient) {
        String code = generateCode();
        patient.setTwoFaCode(code);
        patient.setTwoFaCodeExpiry(LocalDateTime.now().plusMinutes(expiryMinutes));
        patientRepository.save(patient);
        sendOtpEmail(patient.getEmail(), patient.getName(), code);
        return code;
    }

    // ------------------------------------------------------------------ //
    //  Generate, store & email OTP — Therapist
    // ------------------------------------------------------------------ //

    public String generateAndStoreCodeForTherapist(Therapist therapist) {
        String code = generateCode();
        therapist.setTwoFaCode(code);
        therapist.setTwoFaCodeExpiry(LocalDateTime.now().plusMinutes(expiryMinutes));
        therapistRepository.save(therapist);
        sendOtpEmail(therapist.getEmail(), therapist.getName(), code);
        return code;
    }

    // ------------------------------------------------------------------ //
    //  Verify OTP — Patient
    // ------------------------------------------------------------------ //

    public boolean verifyPatientCode(Patient patient, String submittedCode) {
        if (patient.getTwoFaCode() == null || patient.getTwoFaCodeExpiry() == null) return false;
        if (LocalDateTime.now().isAfter(patient.getTwoFaCodeExpiry()))               return false;
        boolean match = patient.getTwoFaCode().equals(submittedCode.trim());
        if (match) {
            patient.setTwoFaCode(null);
            patient.setTwoFaCodeExpiry(null);
            patientRepository.save(patient);
        }
        return match;
    }

    // ------------------------------------------------------------------ //
    //  Verify OTP — Therapist
    // ------------------------------------------------------------------ //

    public boolean verifyTherapistCode(Therapist therapist, String submittedCode) {
        if (therapist.getTwoFaCode() == null || therapist.getTwoFaCodeExpiry() == null) return false;
        if (LocalDateTime.now().isAfter(therapist.getTwoFaCodeExpiry()))               return false;
        boolean match = therapist.getTwoFaCode().equals(submittedCode.trim());
        if (match) {
            therapist.setTwoFaCode(null);
            therapist.setTwoFaCodeExpiry(null);
            therapistRepository.save(therapist);
        }
        return match;
    }

    // ------------------------------------------------------------------ //
    //  Email dispatch (async so it doesn't block the HTTP response)
    // ------------------------------------------------------------------ //

    @Async
    protected void sendOtpEmail(String toEmail, String name, String code) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail, appName + " Security");
            helper.setTo(toEmail);
            helper.setSubject(appName + " – Your Sign-In Code: " + code);
            helper.setText(buildHtmlEmail(name, code), true); // true = HTML

            mailSender.send(message);
            log.info("[2FA] OTP email sent to {}", toEmail);

        } catch (Exception e) {
            // Log but don't crash — the code is already in DB, user can resend
            log.error("[2FA] Failed to send OTP email to {}: {}", toEmail, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ //
    //  HTML email template
    // ------------------------------------------------------------------ //

    private String buildHtmlEmail(String name, String code) {
        String expiry = LocalDateTime.now()
                .plusMinutes(expiryMinutes)
                .format(DateTimeFormatter.ofPattern("hh:mm a"));

        // Split code into individual digit spans for styling
        StringBuilder digits = new StringBuilder();
        for (char c : code.toCharArray()) {
            digits.append(
                "<span style='display:inline-block;width:44px;height:54px;line-height:54px;" +
                "text-align:center;font-size:28px;font-weight:700;color:#4f46e5;" +
                "background:#f5f3ff;border-radius:10px;margin:0 4px;'>" + c + "</span>"
            );
        }

        return """
        <!DOCTYPE html>
        <html lang="en">
        <head><meta charset="UTF-8"></head>
        <body style="margin:0;padding:0;background:#f9fafb;font-family:'Segoe UI',Arial,sans-serif;">
          <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f9fafb;padding:40px 0;">
            <tr><td align="center">
              <table width="560" cellpadding="0" cellspacing="0"
                     style="background:#ffffff;border-radius:20px;overflow:hidden;
                            box-shadow:0 4px 24px rgba(0,0,0,0.08);">

                <!-- Header -->
                <tr>
                  <td style="background:linear-gradient(135deg,#4f46e5,#7c3aed);
                              padding:36px 40px;text-align:center;">
                    <div style="font-size:32px;margin-bottom:8px;">💜</div>
                    <h1 style="margin:0;color:#ffffff;font-size:24px;font-weight:700;">
                      %s
                    </h1>
                    <p style="margin:6px 0 0;color:rgba(255,255,255,0.8);font-size:14px;">
                      Secure Sign-In Verification
                    </p>
                  </td>
                </tr>

                <!-- Body -->
                <tr>
                  <td style="padding:36px 40px;">
                    <p style="margin:0 0 8px;color:#374151;font-size:16px;">
                      Hi <strong>%s</strong>,
                    </p>
                    <p style="margin:0 0 28px;color:#6b7280;font-size:14px;line-height:1.6;">
                      Someone (hopefully you!) is signing in to your %s account.
                      Use the code below to complete your sign-in. It expires at <strong>%s</strong>.
                    </p>

                    <!-- OTP digits -->
                    <div style="text-align:center;margin:28px 0;">
                      %s
                    </div>

                    <p style="text-align:center;margin:20px 0 28px;
                               color:#9ca3af;font-size:12px;">
                      This code is valid for <strong>%d minutes</strong> and can only be used once.
                    </p>

                    <div style="background:#fef2f2;border-left:4px solid #ef4444;
                                border-radius:0 8px 8px 0;padding:14px 16px;">
                      <p style="margin:0;color:#dc2626;font-size:13px;">
                        <strong>⚠ Didn't request this?</strong>
                        Someone may be trying to access your account.
                        Change your password immediately.
                      </p>
                    </div>
                  </td>
                </tr>

                <!-- Footer -->
                <tr>
                  <td style="background:#f9fafb;padding:20px 40px;text-align:center;
                              border-top:1px solid #e5e7eb;">
                    <p style="margin:0;color:#9ca3af;font-size:12px;">
                      %s · Your mental wellness platform<br>
                      This is an automated message, please do not reply.
                    </p>
                  </td>
                </tr>

              </table>
            </td></tr>
          </table>
        </body>
        </html>
        """.formatted(appName, name, appName, expiry, digits.toString(), expiryMinutes, appName);
    }

    // ------------------------------------------------------------------ //
    //  Helpers
    // ------------------------------------------------------------------ //

    private String generateCode() {
        int code = 100_000 + random.nextInt(900_000);
        return String.valueOf(code);
    }
}
