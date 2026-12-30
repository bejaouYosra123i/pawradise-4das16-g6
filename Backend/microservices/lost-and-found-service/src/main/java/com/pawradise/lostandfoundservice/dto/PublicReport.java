package com.pawradise.lostandfoundservice.dto;

import com.pawradise.lostandfoundservice.entity.*;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Allowlisted fields for public browsing. Free text, exact coordinates and case records stay private. */
public record PublicReport(Long id, String reportType, String animalType, String breed,
        String color, String size, String photoUrl, String city, CaseStatus status,
        LocalDateTime openedAt, LocalDateTime closedAt, boolean inAdoption, String petName,
        LocalDate lostDate, LocalDate foundDate, Boolean injured, Boolean medicalPriority) {
    public static PublicReport from(Report report) {
        LostReport lost = report instanceof LostReport l ? l : null;
        FoundReport found = report instanceof FoundReport f ? f : null;
        return new PublicReport(report.getId(), report.getReportType(), report.getAnimalType(),
                report.getBreed(), report.getColor(), report.getSize(), report.getPhotoUrl(),
                report.getCity(), report.getStatus(), report.getOpenedAt(), report.getClosedAt(),
                report.isInAdoption(), lost == null ? null : lost.getPetName(),
                lost == null ? null : lost.getLostDate(), found == null ? null : found.getFoundDate(),
                found == null ? null : found.getInjured(), lost == null ? null : lost.getMedicalPriority());
    }
}
