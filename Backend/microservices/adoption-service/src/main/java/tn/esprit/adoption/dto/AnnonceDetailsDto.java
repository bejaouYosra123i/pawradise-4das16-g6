package tn.esprit.adoption.dto;

import java.time.LocalDate;

public record AnnonceDetailsDto(
        Long id,
        String idAnimal,
        String idRefuge,
        String description,
        LocalDate dateAnnonce,
        boolean disponible,
        long nombreCandidatures,
        ReportDto rapportLostAndFound,
        String origine,
        String statutMission
) {}
