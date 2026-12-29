package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import tn.esprit.marketplace.entity.enums.DeliveryStatus;

@Schema(description = "Admin request to update parcel delivery status")
public record DeliveryStatusRequest(
        @Schema(description = "New delivery status", example = "SHIPPED")
        @NotNull DeliveryStatus status) {
}
