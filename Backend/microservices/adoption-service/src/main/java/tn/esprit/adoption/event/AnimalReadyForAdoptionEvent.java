package tn.esprit.adoption.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnimalReadyForAdoptionEvent(
        Long missionId,
        String missionCode,
        Long animalId,
        String animalType,
        String refugeZone,
        String animalCondition,
        String readySince
) {}
