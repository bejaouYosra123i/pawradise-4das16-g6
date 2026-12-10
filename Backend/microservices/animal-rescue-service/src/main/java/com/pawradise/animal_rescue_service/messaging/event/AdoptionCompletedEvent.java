package com.pawradise.animal_rescue_service.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AdoptionCompletedEvent(
        Long annonceId,
        Long candidatureId,
        String idAnimal,
        String idRefuge,
        String idCandidat,
        String dateAdoption
) {
}
