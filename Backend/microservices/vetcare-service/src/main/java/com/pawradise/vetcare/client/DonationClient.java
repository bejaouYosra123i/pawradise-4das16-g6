package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.CampaignPage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "donation-service", fallbackFactory = DonationClientFallbackFactory.class)
public interface DonationClient {

    @GetMapping("/api/donations/campaigns")
    CampaignPage campaigns(@RequestParam("status") String status,
                           @RequestParam("shelterId") String shelterId);
}
