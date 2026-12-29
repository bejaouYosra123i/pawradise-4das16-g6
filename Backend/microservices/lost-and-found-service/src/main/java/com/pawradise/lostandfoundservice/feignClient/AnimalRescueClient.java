package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.RescueMissionDto;
import com.pawradise.lostandfoundservice.dto.RescueRequestResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "animal-rescue-service", fallbackFactory = AnimalRescueClientFallbackFactory.class)
public interface AnimalRescueClient {

    @GetMapping("/api/rescue/requests")
    List<RescueRequestResponseDto> getRequests(@RequestParam(value = "status", required = false) String status);

    @GetMapping("/api/rescue/missions")
    List<RescueMissionDto> getMissions(@RequestParam(value = "status", required = false) String status);
}
