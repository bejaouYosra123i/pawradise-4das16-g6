package com.pawradise.vetcare;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.ConsultationRepository;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import com.pawradise.vetcare.services.AppointmentManagementService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentOwnershipTest {

    @Mock AppointmentRepository repo;
    @Mock VeterinarianRepository vets;
    @Mock ConsultationRepository consultations;
    @InjectMocks AppointmentManagementService service;

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anotherUserCannotCancel() {
        login("bob", "ROLE_USER");
        appointmentBookedBy("alice");

        assertThrows(AccessDeniedException.class, () -> service.cancel(1L));
        verify(repo, never()).save(any());
    }

    @Test
    void creatorCanCancel() {
        login("alice", "ROLE_USER");
        Appointment a = appointmentBookedBy("alice");
        when(repo.save(a)).thenReturn(a);

        assertEquals(AppointmentStatus.CANCELLED, service.cancel(1L).getStatus());
    }

    @Test
    void adminCanCancelAnyAppointment() {
        login("admin", "ROLE_ADMIN");
        Appointment a = appointmentBookedBy(null);
        when(repo.save(a)).thenReturn(a);

        assertEquals(AppointmentStatus.CANCELLED, service.cancel(1L).getStatus());
    }

    private Appointment appointmentBookedBy(String user) {
        Appointment a = new Appointment();
        a.setId(1L);
        a.setCreatedBy(user);
        when(repo.findById(1L)).thenReturn(Optional.of(a));
        return a;
    }

    private void login(String user, String role) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(user, "n/a", role));
    }
}
