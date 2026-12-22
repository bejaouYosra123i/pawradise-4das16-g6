package tn.esprit.adoption.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VaccinationStatusDto(
        Long animalId,
        boolean upToDate,
        List<String> overdueVaccines,
        List<VaccinationDto> vaccinations
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record VaccinationDto(
            Long id,
            Long animalId,
            String vaccineName,
            String vaccineType,
            String batchNumber,
            String administeredAt,
            String nextDueDate
    ) {}
}