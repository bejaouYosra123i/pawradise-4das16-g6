package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RescueMissionDto(
        Long id,
        String missionCode,
        String status,
        String createdAt,
        String startedAt,
        String completedAt,
        String animalCondition,
        String outcome,
        Boolean readyForAdoption,
        Long requestId,
        Long teamId
) {}
