package com.pawradise.vetcare.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record TreatmentEstimateRequest(
        @NotNull Long animalId,
        @NotBlank String shelterId,
        @NotEmpty @Valid List<Item> items) {

    public record Item(@NotBlank String product, @Min(1) int quantity) {}
}
