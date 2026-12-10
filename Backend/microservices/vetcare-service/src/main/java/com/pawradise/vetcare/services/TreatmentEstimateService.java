package com.pawradise.vetcare.services;

import com.pawradise.vetcare.client.DonationClient;
import com.pawradise.vetcare.client.MarketplaceClient;
import com.pawradise.vetcare.dto.CampaignDto;
import com.pawradise.vetcare.dto.ProductDto;
import com.pawradise.vetcare.dto.TreatmentEstimate;
import com.pawradise.vetcare.dto.TreatmentEstimateRequest;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TreatmentEstimateService {

    private final MarketplaceClient marketplace;
    private final DonationClient donation;
    private final MedicalRecordRepository recordRepo;

    /** Feature 4 (sync, calls Marketplace + Donation) */
    public TreatmentEstimate estimate(TreatmentEstimateRequest r) {
        if (!recordRepo.existsByAnimalId(r.animalId())) {
            throw new ResourceNotFoundException("No medical record for animal " + r.animalId());
        }

        List<TreatmentEstimate.Line> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        boolean allAvailable = true;

        for (TreatmentEstimateRequest.Item item : r.items()) {
            ProductDto best = findCheapest(item);
            if (best == null) {
                allAvailable = false;
                lines.add(new TreatmentEstimate.Line(item.product(), item.quantity(),
                        null, null, null, false));
            } else {
                BigDecimal lineTotal = best.price().multiply(BigDecimal.valueOf(item.quantity()));
                total = total.add(lineTotal);
                lines.add(new TreatmentEstimate.Line(item.product(), item.quantity(),
                        best.name(), best.price(), lineTotal, true));
            }
        }

        BigDecimal funds = availableFunds(r.shelterId());
        boolean enough = total.compareTo(funds) <= 0;
        BigDecimal shortfall = enough ? BigDecimal.ZERO : total.subtract(funds);

        return new TreatmentEstimate(r.animalId(), lines, total, funds,
                allAvailable && enough, shortfall);
    }

    private ProductDto findCheapest(TreatmentEstimateRequest.Item item) {
        try {
            return marketplace.search(item.product()).stream()
                    .filter(p -> p.available() && p.stockQuantity() >= item.quantity() && p.price() != null)
                    .min(Comparator.comparing(ProductDto::price))
                    .orElse(null);
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Marketplace service is unavailable");
        }
    }

    private BigDecimal availableFunds(String shelterId) {
        try {
            return donation.campaigns("ACTIVE", shelterId).items().stream()
                    .map(CampaignDto::currentAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Donation service is unavailable");
        }
    }
}
