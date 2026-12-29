package com.pawradise.vetcare.event;

import java.time.LocalDate;

public record VaccinationAddedEvent(
        Long vaccinationId, Long animalId, String vaccineName,
        LocalDate administeredAt, LocalDate nextDueDate) {}
