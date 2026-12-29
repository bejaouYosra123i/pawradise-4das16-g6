package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VaccinationStatusDto(
        Long animalId,
        boolean upToDate,
        List<String> overdueVaccines
) {}
