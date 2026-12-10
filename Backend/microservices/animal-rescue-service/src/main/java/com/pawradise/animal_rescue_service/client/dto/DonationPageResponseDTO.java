package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationPageResponseDTO<T>(
        List<T> items,
        Integer page,
        Integer limit,
        Long total
) {
}
