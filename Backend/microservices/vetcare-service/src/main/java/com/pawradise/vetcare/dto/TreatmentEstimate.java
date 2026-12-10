package com.pawradise.vetcare.dto;

import java.math.BigDecimal;
import java.util.List;

public record TreatmentEstimate(
        Long animalId, List<Line> lines, BigDecimal totalCost,
        BigDecimal availableFunds, boolean feasible, BigDecimal shortfall) {

    public record Line(String requested, int quantity, String productName,
                       BigDecimal unitPrice, BigDecimal lineTotal, boolean available) {}
}
