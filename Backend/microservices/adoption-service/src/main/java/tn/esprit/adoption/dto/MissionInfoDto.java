package tn.esprit.adoption.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MissionInfoDto(
        Long id,
        String missionCode,
        String status,
        String animalCondition,
        String outcome,
        Long requestId,
        Long teamId
) {}