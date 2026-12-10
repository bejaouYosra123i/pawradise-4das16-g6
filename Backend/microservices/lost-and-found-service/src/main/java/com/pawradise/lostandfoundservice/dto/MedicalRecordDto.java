package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MedicalRecordDto(
        Long id,
        Long animalId,
        String bloodType,
        String allergies,
        String chronicConditions,
        String createdAt,
        String lastUpdated
) {}
