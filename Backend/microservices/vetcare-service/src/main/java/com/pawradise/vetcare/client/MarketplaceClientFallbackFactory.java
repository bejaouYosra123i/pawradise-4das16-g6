package com.pawradise.vetcare.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class MarketplaceClientFallbackFactory implements FallbackFactory<MarketplaceClient> {

    @Override
    public MarketplaceClient create(Throwable cause) {
        return search -> {
            throw RemoteErrors.translate("Marketplace", "Products '" + search + "'", cause);
        };
    }
}
