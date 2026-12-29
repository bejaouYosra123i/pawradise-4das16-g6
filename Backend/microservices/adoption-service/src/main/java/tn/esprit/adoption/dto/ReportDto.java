package tn.esprit.adoption.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReportDto(
        Long id,
        String reportType,
        String animalType,
        String breed,
        String color,
        String size,
        String distinctiveMarks,
        String photoUrl,
        String city,
        String status,
        Boolean injured,
        Long animalId,
        Long adoptionListingId,
        LocalDate foundDate,
        Boolean rescueReferralSent) {

    public ReportDto withStatus(String newStatus) {
        return new ReportDto(
                id,
                reportType,
                animalType,
                breed,
                color,
                size,
                distinctiveMarks,
                photoUrl,
                city,
                newStatus,
                injured,
                animalId,
                adoptionListingId,
                foundDate,
                rescueReferralSent
        );
    }
}