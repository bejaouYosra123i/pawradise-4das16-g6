package tn.esprit.adoption.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DonationRequestResponseDto(
        @JsonProperty("_id") String id,
        String requesterType,
        String requesterId,
        String rescueMissionId,
        String status,
        String createdAt
) {}