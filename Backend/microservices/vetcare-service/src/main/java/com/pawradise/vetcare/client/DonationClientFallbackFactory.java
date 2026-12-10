package com.pawradise.vetcare.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class DonationClientFallbackFactory implements FallbackFactory<DonationClient> {

    @Override
    public DonationClient create(Throwable cause) {
        return (status, shelterId) -> {
            throw RemoteErrors.translate("Donation", "Campaigns of shelter " + shelterId, cause);
        };
    }
}
