package tn.esprit.adoption.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.dto.MissionInfoDto;

import java.util.List;

@Slf4j
@Component
public class AnimalRescueClientFallbackFactory implements FallbackFactory<AnimalRescueClient> {

    @Override
    public AnimalRescueClient create(Throwable cause) {
        log.warn("animal-rescue-service indisponible : {}", cause.getMessage());
        return new AnimalRescueClient() {
            @Override
            public List<MissionInfoDto> getAllMissions() { return List.of(); }

            @Override
            public MissionInfoDto getMission(Long id) { return null; }
        };
    }
}