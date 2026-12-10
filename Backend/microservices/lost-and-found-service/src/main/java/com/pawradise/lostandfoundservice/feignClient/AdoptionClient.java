package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.AnnonceAdoptionDto;
import com.pawradise.lostandfoundservice.dto.CandidatureDto;
import com.pawradise.lostandfoundservice.dto.CreateAnnonceRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@FeignClient(name = "adoption-service", dismiss404 = true, fallbackFactory = AdoptionClientFallbackFactory.class)
public interface AdoptionClient {

    @PostMapping("/api/annonces")
    AnnonceAdoptionDto createAnnonce(@RequestBody CreateAnnonceRequest request);

    @GetMapping("/api/annonces")
    List<AnnonceAdoptionDto> getAllAnnonces();

    @GetMapping("/api/annonces/{id}")
    AnnonceAdoptionDto getAnnonce(@PathVariable("id") Long id);

    @PatchMapping("/api/annonces/{id}/cloturer")
    AnnonceAdoptionDto cloturerAnnonce(@PathVariable("id") Long id);

    @GetMapping("/api/annonces/{annonceId}/candidatures")
    List<CandidatureDto> getCandidatures(@PathVariable("annonceId") Long annonceId);
}
