package com.pawradise.vetcare;

import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinaryClinic;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import com.pawradise.vetcare.repositories.VeterinaryClinicRepository;
import com.pawradise.vetcare.services.VeterinarianService;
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
class VeterinarianServiceTest {

    @Mock VeterinarianRepository repo;
    @Mock VeterinaryClinicRepository clinics;
    @InjectMocks VeterinarianService service;

    @Test
    void creationWithUnknownClinicIsRejected() {
        VeterinaryClinic clinic = new VeterinaryClinic();
        clinic.setId(99L);
        Veterinarian vet = new Veterinarian();
        vet.setClinic(clinic);
        when(clinics.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(vet));
        verify(repo, never()).save(any());
    }
}
