package tn.esprit.adoption.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.adoption.dto.MissionInfoDto;

import java.util.List;

@FeignClient(
        name = "animal-rescue-service",
        dismiss404 = true,
        fallbackFactory = AnimalRescueClientFallbackFactory.class
)
public interface AnimalRescueClient {

    @GetMapping("/api/rescue/missions")
    List<MissionInfoDto> getAllMissions();

    @GetMapping("/api/rescue/missions/{id}")
    MissionInfoDto getMission(@PathVariable("id") Long id);
}