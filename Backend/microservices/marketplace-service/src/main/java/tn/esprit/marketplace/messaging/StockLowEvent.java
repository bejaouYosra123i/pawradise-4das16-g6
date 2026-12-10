package tn.esprit.marketplace.messaging;

public record StockLowEvent(
        Long productId,
        String productName,
        Long sellerId,
        int currentStock,
        int threshold,
        int suggestedRestockQty
) {
}
