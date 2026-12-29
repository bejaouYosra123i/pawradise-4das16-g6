package com.pawradise.vetcare.event;

import com.pawradise.vetcare.config.RabbitConfig;
import com.pawradise.vetcare.services.PostRescueCareService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Async: a completed rescue mission schedules the animal's check-up. */
@Component
@RequiredArgsConstructor
public class RescueMissionCompletedListener {

    private final PostRescueCareService service;

    @RabbitListener(queues = RabbitConfig.MISSION_QUEUE)
    public void onMissionCompleted(RescueMissionCompletedEvent event) {
        service.onMissionCompleted(event);
    }
}
