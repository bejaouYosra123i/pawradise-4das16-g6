package tn.esprit.marketplace.dto;

import tn.esprit.marketplace.entity.enums.DeliveryPriority;
import tn.esprit.marketplace.entity.enums.DeliveryStatus;

public record DeliveryResponse(Long id, Long orderId, DeliveryStatus status,
                               DeliveryPriority priority, String trackingNumber, String address) {
}