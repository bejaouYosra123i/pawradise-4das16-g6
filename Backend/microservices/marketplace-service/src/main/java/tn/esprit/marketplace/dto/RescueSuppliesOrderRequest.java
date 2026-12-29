package tn.esprit.marketplace.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record RescueSuppliesOrderRequest(
        @NotNull Long missionId,
        @NotBlank String campaignId,
        @NotBlank String userId,
        String shippingAddress,
        @NotEmpty @Valid List<OrderLineRequest> items
) {
}
