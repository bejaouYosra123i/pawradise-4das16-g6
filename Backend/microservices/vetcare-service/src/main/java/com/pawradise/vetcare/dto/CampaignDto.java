package com.pawradise.vetcare.dto;

import java.math.BigDecimal;

public record CampaignDto(String title, BigDecimal goalAmount, BigDecimal currentAmount,
                          BigDecimal spentAmount, String currency, String status) {

    public BigDecimal remainingBudget() {
        BigDecimal current = currentAmount != null ? currentAmount : BigDecimal.ZERO;
        BigDecimal spent = spentAmount != null ? spentAmount : BigDecimal.ZERO;
        return current.subtract(spent).max(BigDecimal.ZERO);
    }
}
