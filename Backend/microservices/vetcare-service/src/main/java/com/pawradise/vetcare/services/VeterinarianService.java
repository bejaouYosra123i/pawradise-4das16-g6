package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import com.pawradise.vetcare.repositories.VeterinaryClinicRepository;
import org.springframework.stereotype.Service;

@Service
public class VeterinarianService extends CrudService<Veterinarian> {
    private final VeterinaryClinicRepository clinics;

    public VeterinarianService(VeterinarianRepository repo, VeterinaryClinicRepository clinics) {
        super(repo, "Veterinarian");
        this.clinics = clinics;
    }

    @Override
    protected void resolveReferences(Veterinarian vet) {
        vet.setClinic(required(clinics, vet.getClinic().getId(), "Clinic"));
    }
}
