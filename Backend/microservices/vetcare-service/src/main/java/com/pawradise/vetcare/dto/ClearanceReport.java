package com.pawradise.vetcare.dto;

import java.util.List;

public record ClearanceReport(
        Long animalId, Long annonceId, boolean cleared,
        List<String> blockers, List<String> warnings) {}
