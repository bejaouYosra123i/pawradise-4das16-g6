package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.VeterinarianSpeciality;
import com.pawradise.vetcare.repositories.VeterinarianSpecialityRepository;
import org.springframework.stereotype.Service;

@Service
public class VeterinarianSpecialityService extends CrudService<VeterinarianSpeciality> {
    public VeterinarianSpecialityService(VeterinarianSpecialityRepository repo) { super(repo, "Veterinarian speciality"); }
}
