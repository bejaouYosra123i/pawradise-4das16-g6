package com.pawradise.animal_rescue_service.dto;

import java.math.BigDecimal;
import java.util.List;

public record HybridProcurementResponseDTO(
        Long missionId,
        String missionCode,
        Long teamId,
        String donationRequestId,
        String donationPriority,
        List<String> lowStockWarnings,
        Long marketplaceOrderId,
        String marketplaceTrackingNumber,
        BigDecimal marketplaceTotalAmount,
        String marketplacePaymentStatus,
        List<ResourceRequirementResponseDTO> requirements,
        String procurementSummary
) {
}
