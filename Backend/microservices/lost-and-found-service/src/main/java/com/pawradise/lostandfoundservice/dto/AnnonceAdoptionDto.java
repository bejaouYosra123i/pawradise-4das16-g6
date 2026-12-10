package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnnonceAdoptionDto(
        Long id,
        String idAnimal,
        String idRefuge,
        String description,
        String dateAnnonce,
        Boolean disponible
) {}
