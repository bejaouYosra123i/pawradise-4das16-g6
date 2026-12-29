package com.pawradise.vetcare;

import com.pawradise.vetcare.entities.*;
import com.pawradise.vetcare.event.VaccinationEventPublisher;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.repositories.*;
import com.pawradise.vetcare.services.ConsultationService;
import com.pawradise.vetcare.services.VaccinationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessRulesTest {

    @Mock AppointmentRepository appointments;
    @Mock ConsultationRepository consultations;
    @Mock MedicalRecordRepository records;
    @Mock VeterinarianRepository vets;
    @Mock VaccinationRepository vaccinations;
    @Mock VaccinationEventPublisher publisher;

    @InjectMocks ConsultationService consultationService;
    @InjectMocks VaccinationService vaccinationService;

    private Appointment appointment(Long id, LocalDateTime date, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setId(id);
        a.setDateTime(date);
        a.setStatus(status);
        return a;
    }

    @Test
    void cancelledAppointmentCannotGetAVeterinarian() {
        when(appointments.findById(1L)).thenReturn(Optional.of(
                appointment(1L, LocalDateTime.now().plusDays(1), AppointmentStatus.CANCELLED)));

        assertThrows(ConflictException.class, () -> consultationService.assignVeterinarian(1L, 3L));
    }

    @Test
    void veterinarianCannotBeDoubleBooked() {
        LocalDateTime date = LocalDateTime.now().plusDays(1);
        when(appointments.findById(1L)).thenReturn(Optional.of(
                appointment(1L, date, AppointmentStatus.SCHEDULED)));
        when(vets.findById(3L)).thenReturn(Optional.of(new Veterinarian()));
        when(appointments.findByVeterinarianId(3L)).thenReturn(List.of(
                appointment(2L, date.plusMinutes(15), AppointmentStatus.SCHEDULED)));

        assertThrows(ConflictException.class, () -> consultationService.assignVeterinarian(1L, 3L));
    }

    @Test
    void vaccineNameCaseDoesNotChangeTheStatus() {
        Vaccination recent = vaccination("rabies", LocalDate.now(), LocalDate.now().plusYears(1));
        Vaccination old = vaccination("Rabies", LocalDate.now().minusYears(2), LocalDate.now().minusYears(1));
        when(records.findByAnimalId(10L)).thenReturn(Optional.of(recent.getMedicalRecord()));
        when(vaccinations.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(10L))
                .thenReturn(List.of(recent, old));

        assertTrue(vaccinationService.status(10L).upToDate());
    }

    private Vaccination vaccination(String name, LocalDate given, LocalDate due) {
        MedicalRecord record = new MedicalRecord();
        record.setAnimalId(10L);
        Vaccination v = new Vaccination();
        v.setVaccineName(name);
        v.setAdministeredAt(given);
        v.setNextDueDate(due);
        v.setMedicalRecord(record);
        return v;
    }
}
