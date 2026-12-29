package com.pawradise.vetcare.dto;

public record RescueRequestDto(
        Long id, Long animalId, String animalType,
        String urgencyLevel, Integer urgencyScore, String status) {}
