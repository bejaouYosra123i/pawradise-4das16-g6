package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MarketplaceOrderItemDTO(
        Long productId,
        String productName,
        Long sellerId,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal
) {
}
