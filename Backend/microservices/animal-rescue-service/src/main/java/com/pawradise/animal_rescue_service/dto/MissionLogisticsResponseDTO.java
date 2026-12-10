package com.pawradise.animal_rescue_service.dto;

import java.util.List;

public record MissionLogisticsResponseDTO(
        Long missionId,
        String missionCode,
        Long teamId,
        String donationRequestId,
        String donationRequestStatus,
        String computedPriority,
        List<String> lowStockWarnings,
        List<ResourceRequirementResponseDTO> requirements
) {
}
