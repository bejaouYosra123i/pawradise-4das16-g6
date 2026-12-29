package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.SpecialtyRequest;
import com.pawradise.vetcare.dto.SpecialtyResponse;
import com.pawradise.vetcare.entities.Specialty;
import com.pawradise.vetcare.services.SpecialtyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vetcare/specialties")
@Tag(name = "Specialties", description = "Veterinary specialties")
public class SpecialtyController extends CrudController<Specialty, SpecialtyRequest, SpecialtyResponse> {

    public SpecialtyController(SpecialtyService service) {
        super(service);
    }

    @Override
    Specialty toEntity(SpecialtyRequest r) {
        Specialty e = new Specialty();
        e.setName(r.name());
        e.setDescription(r.description());
        return e;
    }

    @Override
    SpecialtyResponse toResponse(Specialty e) {
        return SpecialtyResponse.from(e);
    }
}
