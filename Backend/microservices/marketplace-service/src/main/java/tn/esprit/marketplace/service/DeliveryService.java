package tn.esprit.marketplace.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.marketplace.dto.DeliveryResponse;
import tn.esprit.marketplace.entity.Delivery;
import tn.esprit.marketplace.entity.Order;
import tn.esprit.marketplace.entity.enums.DeliveryStatus;
import tn.esprit.marketplace.entity.enums.OrderStatus;
import tn.esprit.marketplace.exception.ResourceNotFoundException;
import tn.esprit.marketplace.mapper.OrderMapper;
import tn.esprit.marketplace.messaging.MarketplaceEventPublisher;
import tn.esprit.marketplace.messaging.OrderDeliveredEvent;
import tn.esprit.marketplace.repository.DeliveryRepository;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final OrderMapper mapper;
    private final MarketplaceEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public DeliveryResponse findByOrder(Long orderId) {
        return mapper.toDeliveryResponse(getByOrder(orderId));
    }

    @Transactional(readOnly = true)
    public DeliveryResponse findByTracking(String trackingNumber) {
        Delivery delivery = deliveryRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Livraison introuvable pour le numero " + trackingNumber));
        return mapper.toDeliveryResponse(delivery);
    }

    // Le statut de la livraison fait avancer le statut de la commande
    public DeliveryResponse updateStatus(Long orderId, DeliveryStatus status) {
        Delivery delivery = getByOrder(orderId);
        if (delivery.getStatus() == DeliveryStatus.DELIVERED) {
            throw new IllegalStateException("Cette livraison est deja terminee");
        }
        delivery.updateStatus(status);

        Order order = delivery.getOrder();
        if (status == DeliveryStatus.SHIPPED) {
            order.setStatus(OrderStatus.SHIPPED);
        } else if (status == DeliveryStatus.DELIVERED) {
            order.setStatus(OrderStatus.DELIVERED);
            publishDeliveredEvent(order);
        }
        return mapper.toDeliveryResponse(delivery);
    }

    private void publishDeliveredEvent(Order order) {
        List<OrderDeliveredEvent.OrderDeliveredItem> items = order.getItems().stream()
                .map(i -> new OrderDeliveredEvent.OrderDeliveredItem(
                        i.getProduct().getId(),
                        i.getProductName(),
                        i.getQuantity(),
                        i.getUnitPrice()))
                .toList();
        try {
            eventPublisher.publishOrderDelivered(new OrderDeliveredEvent(
                    order.getId(),
                    order.getUserId(),
                    order.getOrderType() != null ? order.getOrderType().name() : "STANDARD",
                    order.getCampaignId(),
                    order.getRescueMissionId(),
                    order.getTotalAmount(),
                    items
            ));
        } catch (Exception e) {
            log.error("Echec publication OrderDelivered pour commande {} : {}", order.getId(), e.getMessage());
        }
    }

    private Delivery getByOrder(Long orderId) {
        return deliveryRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Livraison de la commande", orderId));
    }
}