package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.marketplace.entity.enums.PaymentMethod;

@Schema(description = "Checkout request converting the active cart into an order")
public record CheckoutRequest(
        @Schema(description = "Delivery address", example = "14 Avenue Habib Bourguiba, Tunis")
        @NotBlank String shippingAddress,
        @Schema(description = "Chosen payment method", example = "CARD_TEST")
        @NotNull PaymentMethod paymentMethod) {
}
