package tn.esprit.adoption.dto;

import java.util.List;

public record DonationRequestCreateDto(
        String requesterType,
        String requesterId,
        String rescueMissionId,
        List<Item> items,
        String priority,
        String note
) {
    public record Item(String resourceId, Integer quantity) {}
}