package com.pawradise.vetcare;

import com.pawradise.vetcare.client.AnimalRescueClient;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.event.RescueMissionCompletedEvent;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import com.pawradise.vetcare.services.PostRescueCareService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionCompletedTest {

    @Mock AppointmentRepository appointments;
    @Mock MedicalRecordRepository records;
    @Mock AnimalRescueClient rescueClient;
    @InjectMocks PostRescueCareService service;

    @Test
    void redeliveredEventCreatesOnlyOneCheckUp() {
        when(appointments.existsByRescueMissionIdAndStatusNot(5L, AppointmentStatus.CANCELLED))
                .thenReturn(false, true);
        RescueMissionCompletedEvent event = new RescueMissionCompletedEvent(5L, 10L, "REFERRED_TO_VET", "Fever");

        service.onMissionCompleted(event);
        service.onMissionCompleted(event);

        verify(appointments, times(1)).save(any(Appointment.class));
    }
}
