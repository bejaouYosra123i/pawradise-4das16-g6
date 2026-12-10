package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationInventoryItemDTO(
        @JsonProperty("_id") String id,
        DonationResourceDTO resourceId,
        Integer quantity,
        Integer minThreshold,
        String location
) {
}
