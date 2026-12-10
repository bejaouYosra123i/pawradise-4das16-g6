package tn.esprit.marketplace.dto;

import tn.esprit.marketplace.entity.enums.TargetAnimal;

import java.util.List;

public record AnimalRecommendationResponse(
        Long animalId,
        TargetAnimal detectedSpecies,
        String allergies,
        boolean vaccinationUpToDate,
        List<String> overdueVaccines,
        List<ProductRecommendationResponse> recommendations
) {
}
