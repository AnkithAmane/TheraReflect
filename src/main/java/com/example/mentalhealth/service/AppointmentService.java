package com.example.mentalhealth.service;

import com.example.mentalhealth.entity.Appointment;
import com.example.mentalhealth.entity.Patient;
import com.example.mentalhealth.entity.Therapist;
import com.example.mentalhealth.repository.AppointmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AppointmentService {

    @Autowired
    private AppointmentRepository appointmentRepository;

    public Appointment scheduleAppointment(Therapist therapist, Patient patient, LocalDateTime time, String link, String notes) {
        Appointment appointment = new Appointment();
        appointment.setTherapist(therapist);
        appointment.setPatient(patient);
        appointment.setAppointmentTime(time);
        appointment.setMeetingLink(link);
        appointment.setNotes(notes);
        appointment.setStatus("SCHEDULED");

        return appointmentRepository.save(appointment);
    }

    public List<Appointment> getAppointmentsForTherapist(Therapist therapist) {
        return appointmentRepository.findByTherapistOrderByAppointmentTimeAsc(therapist);
    }

    public List<Appointment> getAppointmentsForPatient(Patient patient) {
        return appointmentRepository.findByPatientOrderByAppointmentTimeAsc(patient);
    }

    public void cancelAppointment(Long appointmentId) {
        appointmentRepository.findById(appointmentId).ifPresent(app -> {
            app.setStatus("CANCELLED");
            appointmentRepository.save(app);
        });
    }
}