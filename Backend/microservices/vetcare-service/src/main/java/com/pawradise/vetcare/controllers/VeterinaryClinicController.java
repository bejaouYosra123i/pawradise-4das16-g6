package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.ClinicRequest;
import com.pawradise.vetcare.dto.ClinicResponse;
import com.pawradise.vetcare.entities.VeterinaryClinic;
import com.pawradise.vetcare.services.VeterinaryClinicService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vetcare/clinics")
@Tag(name = "Clinics", description = "Veterinary clinics")
public class VeterinaryClinicController extends CrudController<VeterinaryClinic, ClinicRequest, ClinicResponse> {

    public VeterinaryClinicController(VeterinaryClinicService service) {
        super(service);
    }

    @Override
    VeterinaryClinic toEntity(ClinicRequest r) {
        VeterinaryClinic e = new VeterinaryClinic();
        e.setName(r.name());
        e.setDescription(r.description());
        e.setAddress(r.address());
        e.setCity(r.city());
        e.setPhone(r.phone());
        e.setEmail(r.email());
        e.setOpeningHours(r.openingHours());
        e.setEmergencyService(Boolean.TRUE.equals(r.emergencyService()));
        return e;
    }

    @Override
    ClinicResponse toResponse(VeterinaryClinic e) {
        return ClinicResponse.from(e);
    }
}
