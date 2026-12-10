package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VetVaccinationStatusDTO(
        Long animalId,
        boolean upToDate,
        List<String> overdueVaccines,
        List<VetVaccinationDTO> vaccinations
) {
}
