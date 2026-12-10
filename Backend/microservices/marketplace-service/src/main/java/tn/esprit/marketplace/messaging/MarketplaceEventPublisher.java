package tn.esprit.marketplace.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.marketplace.config.RabbitConfig;

@Slf4j
@Service
@RequiredArgsConstructor
public class MarketplaceEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishStockLow(StockLowEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.STOCK_LOW_ROUTING_KEY, event);
        log.info("Notification StockLow envoyee a RabbitMQ : produit {} (stock={}, seuil={})",
                event.productName(), event.currentStock(), event.threshold());
    }

    public void publishOrderDelivered(OrderDeliveredEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ORDER_DELIVERED_ROUTING_KEY, event);
        log.info("Notification OrderDelivered envoyee a RabbitMQ : commande {} (type={}, campaignId={})",
                event.orderId(), event.orderType(), event.campaignId());
    }
}
