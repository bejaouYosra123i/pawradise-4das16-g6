package com.pawradise.vetcare;

import com.pawradise.vetcare.dto.BookAppointmentRequest;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import com.pawradise.vetcare.services.AppointmentManagementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentBookingTest {

    @Mock AppointmentRepository repo;
    @Mock VeterinarianRepository vets;
    @InjectMocks AppointmentManagementService service;

    @Test
    void secondBookingInTheSameSlotIsRejected() {
        LocalDateTime date = LocalDateTime.now().plusDays(1);
        Appointment existing = new Appointment();
        existing.setId(1L);
        existing.setDateTime(date.plusMinutes(10));
        when(repo.findByAnimalId(7L)).thenReturn(List.of(existing));

        assertThrows(ConflictException.class,
                () -> service.book(new BookAppointmentRequest(7L, null, date, "Check-up", null)));
        verify(repo, never()).save(any());
    }
}
