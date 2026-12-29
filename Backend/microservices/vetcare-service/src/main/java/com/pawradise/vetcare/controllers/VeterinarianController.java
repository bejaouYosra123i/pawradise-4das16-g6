package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.VeterinarianRequest;
import com.pawradise.vetcare.dto.VeterinarianResponse;
import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinaryClinic;
import com.pawradise.vetcare.services.VeterinarianService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vetcare/veterinarians")
@Tag(name = "Veterinarians", description = "Veterinarians of the clinics")
public class VeterinarianController extends CrudController<Veterinarian, VeterinarianRequest, VeterinarianResponse> {

    public VeterinarianController(VeterinarianService service) {
        super(service);
    }

    @Override
    Veterinarian toEntity(VeterinarianRequest r) {
        Veterinarian e = new Veterinarian();
        e.setFirstName(r.firstName());
        e.setLastName(r.lastName());
        e.setLicenseNumber(r.licenseNumber());
        e.setPhone(r.phone());
        e.setEmail(r.email());
        e.setUserId(r.userId());
        if (r.status() != null) {
            e.setStatus(r.status());
        }
        VeterinaryClinic clinic = new VeterinaryClinic();
        clinic.setId(r.clinic().id());
        e.setClinic(clinic);
        return e;
    }

    @Override
    VeterinarianResponse toResponse(Veterinarian e) {
        return VeterinarianResponse.from(e);
    }
}
