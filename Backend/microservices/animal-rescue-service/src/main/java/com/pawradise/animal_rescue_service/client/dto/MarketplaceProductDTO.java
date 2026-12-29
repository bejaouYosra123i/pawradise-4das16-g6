package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MarketplaceProductDTO(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        String targetAnimal,
        int stockQuantity,
        boolean available,
        boolean lowStock,
        Long sellerId,
        String shopName,
        Long categoryId,
        String categoryName
) {
}
