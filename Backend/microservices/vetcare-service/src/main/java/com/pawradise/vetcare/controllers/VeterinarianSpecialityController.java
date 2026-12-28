package com.pawradise.vetcare.controllers;
import com.pawradise.vetcare.services.VeterinarianSpecialityService;

import com.pawradise.vetcare.entities.*;
import com.pawradise.vetcare.exceptions.*;
import com.pawradise.vetcare.repositories.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare/veterinarian-specialities")
public class VeterinarianSpecialityController extends CrudController<VeterinarianSpeciality> {
    public VeterinarianSpecialityController(VeterinarianSpecialityService service) { super(service); }
}
