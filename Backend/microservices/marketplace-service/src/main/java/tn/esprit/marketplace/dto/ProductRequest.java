package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.marketplace.entity.enums.TargetAnimal;

import java.math.BigDecimal;

@Schema(description = "Payload to create or update a marketplace product")
public record ProductRequest(
        @Schema(description = "Product display name", example = "Premium Adult Dog Kibble 10kg")
        @NotBlank String name,
        @Schema(description = "Detailed product description", example = "Balanced grain-free nutrition for adult dogs")
        String description,
        @Schema(description = "Unit price in TND (DT)", example = "59.90")
        @NotNull @DecimalMin("0.01") BigDecimal price,
        @Schema(description = "Public HTTPS image URL (optional)", example = "https://images.example.org/dog-kibble.jpg")
        String imageUrl,
        @Schema(description = "Target companion species", example = "DOG")
        TargetAnimal targetAnimal,
        @Schema(description = "Available quantity in stock", example = "25")
        @Min(0) int stockQuantity,
        @Schema(description = "Low-stock alert threshold triggering RabbitMQ stock.low event", example = "5")
        @Min(0) int lowStockThreshold,
        @Schema(description = "ID of the ACTIVE seller shop", example = "1")
        @NotNull Long sellerId,
        @Schema(description = "ID of the product category", example = "1")
        @NotNull Long categoryId) {
}
