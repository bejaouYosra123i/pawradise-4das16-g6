package com.pawradise.animal_rescue_service.client.dto;

import java.util.List;

public record MarketplaceOrderRequestDTO(
        String userId,
        String shippingAddress,
        String paymentMethod,
        List<MarketplaceOrderLineDTO> items
) {
}
