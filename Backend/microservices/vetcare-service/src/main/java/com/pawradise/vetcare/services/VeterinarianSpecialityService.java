package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.VeterinarianSpeciality;
import com.pawradise.vetcare.repositories.SpecialtyRepository;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import com.pawradise.vetcare.repositories.VeterinarianSpecialityRepository;
import org.springframework.stereotype.Service;

@Service
public class VeterinarianSpecialityService extends CrudService<VeterinarianSpeciality> {
    private final VeterinarianRepository veterinarians;
    private final SpecialtyRepository specialties;

    public VeterinarianSpecialityService(VeterinarianSpecialityRepository repo,
                                         VeterinarianRepository veterinarians,
                                         SpecialtyRepository specialties) {
        super(repo, "Veterinarian speciality");
        this.veterinarians = veterinarians;
        this.specialties = specialties;
    }

    @Override
    protected void resolveReferences(VeterinarianSpeciality link) {
        link.setVeterinarian(required(veterinarians, link.getVeterinarian().getId(), "Veterinarian"));
        link.setSpecialty(required(specialties, link.getSpecialty().getId(), "Specialty"));
    }
}
