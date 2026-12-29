package tn.esprit.adoption.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.adoption.dto.VaccinationStatusDto;

@FeignClient(
        name = "vetcare-service",
        dismiss404 = true,
        fallbackFactory = VetCareClientFallbackFactory.class
)
public interface VetCareClient {

    @GetMapping("/api/vetcare/animals/{animalId}/vaccination-status")
    VaccinationStatusDto getVaccinationStatus(@PathVariable("animalId") Long animalId);
}