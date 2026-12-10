package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationResourceDTO(
        @JsonProperty("_id") String id,
        String name,
        String description,
        String unit,
        Boolean active
) {
}
