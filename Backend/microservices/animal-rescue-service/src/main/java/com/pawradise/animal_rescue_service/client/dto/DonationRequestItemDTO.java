package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationRequestItemDTO(
        String resourceId,
        Integer quantity
) {
}
