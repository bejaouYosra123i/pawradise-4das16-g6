package tn.esprit.marketplace.messaging;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.marketplace.config.RabbitConfig;
import tn.esprit.marketplace.entity.SellerNotification;
import tn.esprit.marketplace.repository.SellerNotificationRepository;

@Component
@RequiredArgsConstructor
public class StockLowListener {

    private static final Logger log = LoggerFactory.getLogger(StockLowListener.class);

    private final SellerNotificationRepository notificationRepository;

    @Transactional
    @RabbitListener(queues = RabbitConfig.STOCK_LOW_QUEUE)
    public void onStockLow(StockLowEvent event) {
        SellerNotification notification = new SellerNotification();
        notification.setSellerId(event.sellerId());
        notification.setProductId(event.productId());
        notification.setProductName(event.productName());
        notification.setCurrentStock(event.currentStock());
        notification.setThreshold(event.threshold());
        notification.setSuggestedRestockQty(event.suggestedRestockQty());
        notification.setMessage("Stock faible pour '" + event.productName() + "' ("
                + event.currentStock() + "/" + event.threshold()
                + "). Reassort suggere : +" + event.suggestedRestockQty() + " unites.");

        notificationRepository.save(notification);
        log.info("NOUVELLE NOTIFICATION VENDEUR #{} -> {}", event.sellerId(), notification.getMessage());
    }
}
