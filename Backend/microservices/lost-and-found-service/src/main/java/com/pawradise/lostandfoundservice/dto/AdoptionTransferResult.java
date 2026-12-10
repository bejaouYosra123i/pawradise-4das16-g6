package com.pawradise.lostandfoundservice.dto;

public record AdoptionTransferResult(
        Long reportId,
        Long adoptionListingId,
        String idAnimal,
        long daysWaited,
        String description
) {}
