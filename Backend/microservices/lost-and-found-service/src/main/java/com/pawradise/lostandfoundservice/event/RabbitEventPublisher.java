package com.pawradise.lostandfoundservice.event;

import com.pawradise.lostandfoundservice.config.RabbitConfig;
import com.pawradise.lostandfoundservice.security.SecurityHeaderMessagePostProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RabbitEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final SecurityHeaderMessagePostProcessor securityHeaderPostProcessor;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate,
                                SecurityHeaderMessagePostProcessor securityHeaderPostProcessor) {
        this.rabbitTemplate = rabbitTemplate;
        this.securityHeaderPostProcessor = securityHeaderPostProcessor;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRescueReferral(RescueReferralEvent event) {
        log.info("Publishing {} for report {}", RabbitConfig.ROUTING_KEY_RESCUE_REFERRAL, event.foundReportId());
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROUTING_KEY_RESCUE_REFERRAL,
                event, securityHeaderPostProcessor);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHotzoneAlert(HotzoneAlertEvent event) {
        log.info("Publishing lostfound.lostpet.hotzone for report {}", event.lostReportId());
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROUTING_KEY_HOTZONE,
                event, securityHeaderPostProcessor);
    }
}
