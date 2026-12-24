package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.DonationInventoryItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationPageResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestCreateDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestResponseDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Client OpenFeign vers le microservice partagé donation-service (Node.js) via Eureka.
 */
@FeignClient(name = "donation-service", fallbackFactory = DonationFallbackFactory.class)
public interface DonationClient {

    @GetMapping("/api/resources")
    DonationPageResponseDTO<DonationResourceDTO> getResources(@RequestParam("limit") int limit);

    @GetMapping("/api/resources/inventory")
    DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(@RequestParam("limit") int limit);

    @GetMapping("/api/resources/requests")
    DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
            @RequestParam("rescueMissionId") String rescueMissionId,
            @RequestParam("limit") int limit
    );

    @PostMapping("/api/resources/requests")
    DonationResourceRequestResponseDTO createResourceRequest(
            @RequestBody DonationResourceRequestCreateDTO request
    );
}
