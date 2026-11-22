package com.scc.model;

public record Appointment(
        int id,
        int userId,
        String patientName,
        String treatmentType,
        String symptoms,
        String appointmentDate,
        String appointmentTime,
        String status,
        String treatmentNotes
) {
}