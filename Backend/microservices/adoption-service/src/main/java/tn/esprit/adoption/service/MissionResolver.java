package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.client.AnimalRescueClient;
import tn.esprit.adoption.dto.MissionInfoDto;

@Slf4j
@Component
@RequiredArgsConstructor
public class MissionResolver {

    private final AnimalRescueClient client;

    public MissionInfoDto trouverMission(String idAnimal) {
        if (idAnimal == null) return null;
        try {
            return client.getAllMissions().stream()
                    .filter(m -> m.missionCode() != null
                            && (m.missionCode().contains(idAnimal)
                            || (m.requestId() != null && String.valueOf(m.requestId()).equals(idAnimal))))
                    .findFirst()
                    .orElse(null);
        } catch (Exception e) {
            log.warn("Impossible de récupérer la mission pour l'animal {} : {}", idAnimal, e.getMessage());
            return null;
        }
    }
}