package com.pawradise.lostandfoundservice.dto;

public record CreateAnnonceRequest(
        String idAnimal,
        String idRefuge,
        String description,
        Boolean disponible
) {}
