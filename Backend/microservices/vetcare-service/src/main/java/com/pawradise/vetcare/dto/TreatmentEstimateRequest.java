package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record TreatmentEstimateRequest(
        @Schema(example = "101") @NotNull Long animalId,
        @Schema(example = "S1") @NotBlank String shelterId,
        @NotEmpty @Valid List<Item> items) {

    public record Item(@Schema(example = "vaccine") @NotBlank String product, @Schema(example = "1") @Min(1) int quantity) {}
}
