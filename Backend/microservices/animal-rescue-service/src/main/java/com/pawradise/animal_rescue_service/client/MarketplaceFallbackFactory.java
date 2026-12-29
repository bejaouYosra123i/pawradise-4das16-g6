package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderRequestDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceProductDTO;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MarketplaceFallbackFactory implements FallbackFactory<MarketplaceClient> {

    @Override
    public MarketplaceClient create(Throwable cause) {
        return new MarketplaceClient() {
            @Override
            public List<MarketplaceProductDTO> searchProducts(String targetAnimal, String search) {
                throw RemoteServiceFallbacks.asException("Marketplace", cause);
            }

            @Override
            public MarketplaceOrderResponseDTO createDirectOrder(MarketplaceOrderRequestDTO request) {
                throw RemoteServiceFallbacks.asException("Marketplace", cause);
            }
        };
    }
}
