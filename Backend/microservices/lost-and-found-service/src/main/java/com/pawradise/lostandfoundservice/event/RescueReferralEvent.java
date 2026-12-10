package com.pawradise.lostandfoundservice.event;

import java.time.LocalDate;
import java.util.List;

public record RescueReferralEvent(
        Long foundReportId,
        Long animalId,
        String animalType,
        String reporterName,
        String reporterPhone,
        String description,
        String photoUrl,
        String locationAddress,
        String urgencyLevel,
        int urgencyScore,
        List<String> urgencyReasons,
        Double latitude,
        Double longitude,
        LocalDate foundDate
) {}
