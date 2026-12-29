package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Specialty;
import com.pawradise.vetcare.repositories.SpecialtyRepository;
import org.springframework.stereotype.Service;

@Service
public class SpecialtyService extends CrudService<Specialty> {
    public SpecialtyService(SpecialtyRepository repo) { super(repo, "Specialty"); }
}
