package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.AnnonceDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "adoption-service")
public interface AdoptionClient {

    @GetMapping("/api/annonces/{id}")
    AnnonceDto getAnnonce(@PathVariable("id") Long id);
}
