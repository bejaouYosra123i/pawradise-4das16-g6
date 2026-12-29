package com.pawradise.animal_rescue_service.messaging.publisher;

import com.pawradise.animal_rescue_service.messaging.config.RabbitMQConfig;
import com.pawradise.animal_rescue_service.messaging.event.AnimalReadyForAdoptionEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueMissionCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RescueEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishMissionCompleted(RescueMissionCompletedEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.ROUTING_KEY_MISSION_COMPLETED,
                event
        );
        log.info("Événement RescueMissionCompleted publié : mission {} (issue={}, animal={})",
                event.missionCode(), event.outcome(), event.animalId());
    }

    public void publishAnimalReadyForAdoption(AnimalReadyForAdoptionEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.ROUTING_KEY_ANIMAL_READY_FOR_ADOPTION,
                event
        );
        log.info("Événement AnimalReadyForAdoption publié : mission {} / animal {}",
                event.missionCode(), event.animalId());
    }
}
