package tn.esprit.adoption.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.adoption.dto.DonationRequestCreateDto;
import tn.esprit.adoption.dto.DonationRequestResponseDto;

@FeignClient(
        name = "donation-service",
        dismiss404 = true,
        fallbackFactory = DonationClientFallbackFactory.class
)
public interface DonationClient {

    @PostMapping("/api/resources/requests")
    DonationRequestResponseDto createResourceRequest(
            @RequestBody DonationRequestCreateDto request
    );
}