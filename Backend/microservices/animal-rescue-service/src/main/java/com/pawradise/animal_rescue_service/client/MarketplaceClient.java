package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderRequestDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceProductDTO;
import com.pawradise.animal_rescue.security.MarketplaceFeignConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Client OpenFeign vers le microservice marketplace (nom Eureka = "marketplace").
 */
@FeignClient(
        name = "marketplace",
        configuration = MarketplaceFeignConfiguration.class,
        fallbackFactory = MarketplaceFallbackFactory.class
)
public interface MarketplaceClient {

    @GetMapping("/api/products")
    List<MarketplaceProductDTO> searchProducts(
            @RequestParam(value = "targetAnimal", required = false) String targetAnimal,
            @RequestParam(value = "search", required = false) String search
    );

    @PostMapping("/api/orders")
    MarketplaceOrderResponseDTO createDirectOrder(@RequestBody MarketplaceOrderRequestDTO request);
}
