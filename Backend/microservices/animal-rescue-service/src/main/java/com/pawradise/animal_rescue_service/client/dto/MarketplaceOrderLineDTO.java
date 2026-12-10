package com.pawradise.animal_rescue_service.client.dto;

public record MarketplaceOrderLineDTO(
        Long productId,
        int quantity
) {
}
