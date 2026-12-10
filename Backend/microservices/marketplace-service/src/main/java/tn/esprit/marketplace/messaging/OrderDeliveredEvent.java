package tn.esprit.marketplace.messaging;

import java.math.BigDecimal;
import java.util.List;

public record OrderDeliveredEvent(
        Long orderId,
        String userId,
        String orderType,
        String campaignId,
        Long rescueMissionId,
        BigDecimal totalAmount,
        List<OrderDeliveredItem> items
) {
    public record OrderDeliveredItem(
            Long productId,
            String productName,
            int quantity,
            BigDecimal unitPrice
    ) {
    }
}
