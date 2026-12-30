package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RescueRequestResponseDto(
        Long id,
        Long animalId,
        Long sourceReportId,
        String animalType,
        String description,
        String urgencyLevel,
        String status,
        String reportedAt
) {}
