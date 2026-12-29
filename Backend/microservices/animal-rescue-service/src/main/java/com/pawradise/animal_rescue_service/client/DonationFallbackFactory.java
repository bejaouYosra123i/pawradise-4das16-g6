package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.DonationInventoryItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationPageResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestCreateDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestResponseDTO;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class DonationFallbackFactory implements FallbackFactory<DonationClient> {

    @Override
    public DonationClient create(Throwable cause) {
        return new DonationClient() {
            @Override
            public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                throw RemoteServiceFallbacks.asException("Donation", cause);
            }

            @Override
            public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                throw RemoteServiceFallbacks.asException("Donation", cause);
            }

            @Override
            public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                    String rescueMissionId, int limit) {
                throw RemoteServiceFallbacks.asException("Donation", cause);
            }

            @Override
            public DonationResourceRequestResponseDTO createResourceRequest(
                    DonationResourceRequestCreateDTO request) {
                throw RemoteServiceFallbacks.asException("Donation", cause);
            }
        };
    }
}
