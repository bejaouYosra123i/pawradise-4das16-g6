package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.VeterinaryClinic;
import com.pawradise.vetcare.repositories.VeterinaryClinicRepository;
import org.springframework.stereotype.Service;

@Service
public class VeterinaryClinicService extends CrudService<VeterinaryClinic> {
    public VeterinaryClinicService(VeterinaryClinicRepository repo) { super(repo, "Clinic"); }
}
