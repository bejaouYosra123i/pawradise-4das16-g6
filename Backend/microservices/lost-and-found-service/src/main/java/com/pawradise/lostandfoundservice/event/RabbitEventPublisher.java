package com.pawradise.lostandfoundservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RabbitEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);
    private static final String EXCHANGE = "pawradise.events";

    private final RabbitTemplate rabbitTemplate;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRescueReferral(RescueReferralEvent event) {
        log.info("Publishing lostfound.animal.injured for report {}", event.foundReportId());
        rabbitTemplate.convertAndSend(EXCHANGE, "lostfound.animal.injured", event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHotzoneAlert(HotzoneAlertEvent event) {
        log.info("Publishing lostfound.lostpet.hotzone for report {}", event.lostReportId());
        rabbitTemplate.convertAndSend(EXCHANGE, "lostfound.lostpet.hotzone", event);
    }
}
