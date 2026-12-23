package tn.esprit.marketplace.dto;

import tn.esprit.marketplace.entity.enums.OrderStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SellerOrderResponse(
        Long orderId,
        OrderStatus status,
        LocalDateTime createdAt,
        BigDecimal grossAmount,
        List<OrderItemResponse> items
) {
}