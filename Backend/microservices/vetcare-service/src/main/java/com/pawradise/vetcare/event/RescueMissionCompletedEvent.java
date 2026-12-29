package com.pawradise.vetcare.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The fields VetCare needs from the event published by Animal Rescue. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RescueMissionCompletedEvent(
        Long missionId, Long animalId, String outcome, String animalCondition) {}
