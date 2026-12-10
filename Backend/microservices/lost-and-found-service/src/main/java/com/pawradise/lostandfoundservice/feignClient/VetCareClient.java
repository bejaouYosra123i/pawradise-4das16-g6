package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.MedicalRecordDto;
import com.pawradise.lostandfoundservice.dto.VaccinationStatusDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "vetcare-service", dismiss404 = true, fallbackFactory = VetCareClientFallbackFactory.class)
public interface VetCareClient {

    @GetMapping("/api/vetcare/animals/{animalId}/medical-record")
    MedicalRecordDto getMedicalRecord(@PathVariable("animalId") Long animalId);

    @GetMapping("/api/vetcare/animals/{animalId}/vaccination-status")
    VaccinationStatusDto getVaccinationStatus(@PathVariable("animalId") Long animalId);
}
