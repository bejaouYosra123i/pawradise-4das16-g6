package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CandidatureDto(
        Long id,
        String idCandidat,
        String message,
        String dateDepot,
        String statut
) {}
