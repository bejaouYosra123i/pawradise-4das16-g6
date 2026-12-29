package com.pawradise.vetcare;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.services.AnimalAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnimalAccessTest {

    private final AppointmentRepository repo = mock(AppointmentRepository.class);
    private final AnimalAccess access = new AnimalAccess(repo);

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userCannotReadAnotherAnimal() {
        login("bob", "ROLE_USER");
        when(repo.findByAnimalId(10L)).thenReturn(List.of(bookedBy("alice")));

        assertThrows(AccessDeniedException.class, () -> access.require(10L));
    }

    @Test
    void userReadsTheAnimalTheyBookedFor() {
        login("alice", "ROLE_USER");
        when(repo.findByAnimalId(10L)).thenReturn(List.of(bookedBy("alice")));

        assertDoesNotThrow(() -> access.require(10L));
    }

    @Test
    void bookingAloneGivesNoAccess() {
        login("bob", "ROLE_USER");
        Appointment pending = bookedBy("bob");
        pending.setStatus(AppointmentStatus.SCHEDULED);
        when(repo.findByAnimalId(10L)).thenReturn(List.of(pending));

        assertThrows(AccessDeniedException.class, () -> access.require(10L));
        assertDoesNotThrow(() -> access.requireBooker(pending));
    }

    @Test
    void adminReadsEverything() {
        login("admin", "ROLE_ADMIN");

        assertDoesNotThrow(() -> access.require(10L));
        assertEquals(List.of(10L, 11L), access.visible(List.of(10L, 11L), id -> id));
    }

    private Appointment bookedBy(String user) {
        Appointment a = new Appointment();
        a.setAnimalId(10L);
        a.setCreatedBy(user);
        a.setStatus(AppointmentStatus.COMPLETED);
        return a;
    }

    private void login(String user, String role) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(user, "n/a", role));
    }
}
