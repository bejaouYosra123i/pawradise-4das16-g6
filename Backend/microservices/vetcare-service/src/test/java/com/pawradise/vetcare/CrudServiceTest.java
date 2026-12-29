package com.pawradise.vetcare;

import com.pawradise.vetcare.entities.VeterinaryClinic;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.VeterinaryClinicRepository;
import com.pawradise.vetcare.services.VeterinaryClinicService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrudServiceTest {

    @Mock VeterinaryClinicRepository repo;
    @InjectMocks VeterinaryClinicService service;

    @Test
    void updateOfUnknownClinicIsRejected() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(99L, new VeterinaryClinic()));
        verify(repo, never()).save(any());
    }

    @Test
    void deleteOfUnknownClinicIsRejected() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(99L));
    }
}
