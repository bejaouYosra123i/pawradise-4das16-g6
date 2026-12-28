package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import org.springframework.stereotype.Service;

@Service
public class VeterinarianService extends CrudService<Veterinarian> {
    public VeterinarianService(VeterinarianRepository repo) { super(repo, "Veterinarian"); }
}
