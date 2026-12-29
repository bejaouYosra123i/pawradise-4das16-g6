package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item to add to the buyer's shopping cart")
public record CartItemRequest(
        @Schema(description = "Catalog product ID", example = "2")
        @NotNull Long productId,
        @Schema(description = "Quantity to add", example = "1")
        @Min(1) int quantity) {
}
