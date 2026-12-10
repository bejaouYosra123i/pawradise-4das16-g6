package com.pawradise.vetcare.dto;

public record RescueMissionDto(
        Long id, String status, String outcome,
        Boolean readyForAdoption, String animalCondition, Long requestId) {}
