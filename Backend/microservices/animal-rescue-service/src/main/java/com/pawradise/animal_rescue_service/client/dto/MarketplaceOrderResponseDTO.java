package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MarketplaceOrderResponseDTO(
        Long id,
        String userId,
        String status,
        BigDecimal totalAmount,
        String shippingAddress,
        String createdAt,
        List<MarketplaceOrderItemDTO> items,
        String paymentStatus,
        String trackingNumber
) {
}
