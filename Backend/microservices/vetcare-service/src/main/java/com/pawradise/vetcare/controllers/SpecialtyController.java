package com.pawradise.vetcare.controllers;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.services.SpecialtyService;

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
@RequestMapping("/api/vetcare/specialties")
@Tag(name = "Specialties", description = "Veterinary specialties")
public class SpecialtyController extends CrudController<Specialty> {
    public SpecialtyController(SpecialtyService service) { super(service); }
}
