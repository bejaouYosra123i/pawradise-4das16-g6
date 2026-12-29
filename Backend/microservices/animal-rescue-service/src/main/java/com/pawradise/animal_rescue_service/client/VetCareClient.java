package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers le microservice vetcare-service (resolution par nom Eureka).
 */
@FeignClient(name = "vetcare-service", fallbackFactory = VetCareFallbackFactory.class)
public interface VetCareClient {

    @GetMapping("/api/vetcare/animals/{animalId}/medical-record")
    VetMedicalRecordDTO getMedicalRecord(@PathVariable("animalId") Long animalId);

    @GetMapping("/api/vetcare/animals/{animalId}/vaccination-status")
    VetVaccinationStatusDTO getVaccinationStatus(@PathVariable("animalId") Long animalId);
}
