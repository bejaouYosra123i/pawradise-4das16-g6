package com.pawradise.animal_rescue_service.client.dto;

import java.util.List;

public record DonationResourceRequestCreateDTO(
        String requesterType,
        String requesterId,
        String rescueMissionId,
        List<DonationRequestItemDTO> items,
        String priority,
        String note
) {
}
