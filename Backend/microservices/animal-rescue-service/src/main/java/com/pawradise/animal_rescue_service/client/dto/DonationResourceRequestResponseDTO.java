package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationResourceRequestResponseDTO(
        @JsonProperty("_id") String id,
        String requesterType,
        String requesterId,
        String rescueMissionId,
        List<DonationRequestItemDTO> items,
        String priority,
        String note,
        String status,
        String createdAt,
        String updatedAt
) {
}
