package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.RescueMissionDto;
import com.pawradise.vetcare.dto.RescueRequestDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "animal-rescue-service", fallbackFactory = AnimalRescueClientFallbackFactory.class)
public interface AnimalRescueClient {

    @GetMapping("/api/rescue/requests/{id}")
    RescueRequestDto getRequest(@PathVariable("id") Long id);

    @GetMapping("/api/rescue/missions/{id}")
    RescueMissionDto getMission(@PathVariable("id") Long id);
}
