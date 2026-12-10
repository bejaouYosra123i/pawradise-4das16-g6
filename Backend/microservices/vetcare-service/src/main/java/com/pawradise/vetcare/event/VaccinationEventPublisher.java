package com.pawradise.vetcare.event;

import com.pawradise.vetcare.config.RabbitConfig;
import com.pawradise.vetcare.entities.Vaccination;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Component
@RequiredArgsConstructor
public class VaccinationEventPublisher {

    public static final String KEY_VACCINATION_ADDED = "vetcare.vaccination.added";
    public static final String KEY_VACCINE_DUE = "vetcare.vaccine.due";

    private final RabbitTemplate rabbitTemplate;

    /** Feature 6 */
    public void publishAdded(Vaccination v) {
        VaccinationAddedEvent event = new VaccinationAddedEvent(
                v.getId(), v.getMedicalRecord().getAnimalId(), v.getVaccineName(),
                v.getAdministeredAt(), v.getNextDueDate());
        send(KEY_VACCINATION_ADDED, event);
    }

    /** Feature 7 */
    public void publishDue(VaccineDueEvent event) {
        send(KEY_VACCINE_DUE, event);
    }

    // inside a transaction: publish only after a successful commit
    private void send(String routingKey, Object payload) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doSend(routingKey, payload);
                }
            });
        } else {
            doSend(routingKey, payload);
        }
    }

    private void doSend(String routingKey, Object payload) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, payload);
        log.info("Event published: {} -> {}", routingKey, payload);
    }
}
