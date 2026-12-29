package com.pawradise.animal_rescue_service.messaging.event;

import java.time.LocalDateTime;

public record HotzoneAlertEvent(
        Long lostReportId,
        String petName,
        String animalType,
        String breed,
        String color,
        String size,
        String distinctiveMarks,
        String photoUrl,
        Double centroidLatitude,
        Double centroidLongitude,
        double radiusKm,
        int sightingsCount,
        LocalDateTime firstSeenAt,
        LocalDateTime lastSeenAt,
        boolean medicalPriority,
        String medicalAlert,
        String ownerId
) {}
