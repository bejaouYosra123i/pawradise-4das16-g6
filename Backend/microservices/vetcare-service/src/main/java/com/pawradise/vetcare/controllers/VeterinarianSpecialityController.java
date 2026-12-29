package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.VeterinarianSpecialityRequest;
import com.pawradise.vetcare.dto.VeterinarianSpecialityResponse;
import com.pawradise.vetcare.entities.Specialty;
import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinarianSpeciality;
import com.pawradise.vetcare.services.VeterinarianSpecialityService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vetcare/veterinarian-specialities")
@Tag(name = "Veterinarian specialities", description = "Links between veterinarians and specialties")
public class VeterinarianSpecialityController extends CrudController<VeterinarianSpeciality, VeterinarianSpecialityRequest, VeterinarianSpecialityResponse> {

    public VeterinarianSpecialityController(VeterinarianSpecialityService service) {
        super(service);
    }

    @Override
    VeterinarianSpeciality toEntity(VeterinarianSpecialityRequest r) {
        VeterinarianSpeciality e = new VeterinarianSpeciality();
        e.setName(r.name());
        e.setDescription(r.description());
        Veterinarian veterinarian = new Veterinarian();
        veterinarian.setId(r.veterinarian().id());
        e.setVeterinarian(veterinarian);
        Specialty specialty = new Specialty();
        specialty.setId(r.specialty().id());
        e.setSpecialty(specialty);
        return e;
    }

    @Override
    VeterinarianSpecialityResponse toResponse(VeterinarianSpeciality e) {
        return VeterinarianSpecialityResponse.from(e);
    }
}
