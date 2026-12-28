package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** The 30-minute rule, shared by animal and veterinarian agendas. */
final class Slots {

    static final int MINUTES = 30;

    private Slots() {}

    static boolean clashes(List<Appointment> agenda, Long ignoredId, LocalDateTime date) {
        return agenda.stream()
                .filter(a -> ignoredId == null || !ignoredId.equals(a.getId()))
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .anyMatch(a -> Math.abs(Duration.between(a.getDateTime(), date).toMinutes()) < MINUTES);
    }
}
