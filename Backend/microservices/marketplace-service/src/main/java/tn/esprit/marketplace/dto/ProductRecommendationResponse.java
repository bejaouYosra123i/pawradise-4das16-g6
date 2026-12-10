package tn.esprit.marketplace.dto;

import java.util.List;

public record ProductRecommendationResponse(
        ProductResponse product,
        int score,
        List<String> reasons
) {
}
