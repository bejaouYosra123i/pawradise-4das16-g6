package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.ProductDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;

@FeignClient(name = "marketplace", fallbackFactory = MarketplaceClientFallbackFactory.class)
public interface MarketplaceClient {

    @GetMapping("/api/products")
    List<ProductDto> search(@RequestParam("search") String search);
}
