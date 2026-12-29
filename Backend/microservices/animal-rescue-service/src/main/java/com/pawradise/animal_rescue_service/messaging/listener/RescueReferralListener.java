package com.pawradise.animal_rescue_service.messaging.listener;

import com.pawradise.animal_rescue_service.messaging.config.RabbitMQConfig;
import com.pawradise.animal_rescue_service.messaging.event.HotzoneAlertEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueReferralRequestedEvent;
import com.pawradise.animal_rescue_service.messaging.service.AsyncRescueEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RescueReferralListener {

    private final AsyncRescueEventService asyncRescueEventService;

    @RabbitListener(queues = RabbitMQConfig.HOTZONE_QUEUE)
    public void onHotzone(HotzoneAlertEvent event) {
        asyncRescueEventService.handleHotzone(event);
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_RESCUE_REFERRAL_REQUESTED)
    public void onRescueReferralRequested(RescueReferralRequestedEvent event) {
        log.info("Rescue referral for report {}", event.reportId());
        asyncRescueEventService.handleRescueReferralRequested(event);
    }
}
