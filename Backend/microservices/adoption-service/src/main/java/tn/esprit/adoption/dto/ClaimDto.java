package tn.esprit.adoption.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ClaimDto(
        Long id,
        String status
) {}