package tn.esprit.marketplace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.marketplace.entity.enums.PaymentMethod;
import tn.esprit.marketplace.entity.enums.TargetAnimal;

import java.math.BigDecimal;

public record AdoptionKitOrderRequest(
        @NotNull Long candidatureId,
        @NotBlank String userId,
        @NotBlank String shippingAddress,
        @NotNull TargetAnimal targetAnimal,
        @NotNull PaymentMethod paymentMethod,
        BigDecimal maxBudget
) {
}
