package tn.esprit.marketplace.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.dto.AnimalRecommendationResponse;
import tn.esprit.marketplace.dto.ProductRequest;
import tn.esprit.marketplace.dto.ProductResponse;
import tn.esprit.marketplace.entity.enums.TargetAnimal;
import tn.esprit.marketplace.service.ProductService;

import java.util.List;
import tn.esprit.marketplace.service.SellerService;
import tn.esprit.marketplace.dto.SellerResponse;
import tn.esprit.marketplace.entity.enums.SellerStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final SellerService sellerService;

    @PostMapping
    public ResponseEntity<ProductResponse> create(
            @Valid @RequestBody ProductRequest request,
            JwtAuthenticationToken authentication) {

        verifySeller(request.sellerId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.create(request));
    }

    @GetMapping
    public List<ProductResponse> findAll(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) TargetAnimal targetAnimal,
            @RequestParam(required = false) String search) {
        return productService.findAll(categoryId, sellerId, targetAnimal, search);
    }

    @GetMapping("/{id}")
    public ProductResponse findById(@PathVariable Long id) {
        return productService.findById(id);
    }

    @GetMapping("/recommendations/{animalId}")
    public AnimalRecommendationResponse recommendForAnimal(
            @PathVariable Long animalId,
            @RequestParam(required = false) TargetAnimal targetAnimal) {
        return productService.recommendForAnimal(animalId, targetAnimal);
    }

    @PutMapping("/{id}")
    public ProductResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request,
            JwtAuthenticationToken authentication) {

        ProductResponse product = productService.findById(id);

        verifySeller(product.sellerId(), authentication);

        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        ProductResponse product = productService.findById(id);

        verifySeller(product.sellerId(), authentication);

        productService.delete(id);

        return ResponseEntity.noContent().build();
    }
    private void verifySeller(
            Long sellerId,
            JwtAuthenticationToken authentication) {

        SellerResponse seller = sellerService.findById(sellerId);

        if (!seller.userId().equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Vous ne possedez pas cette boutique"
            );
        }

        if (seller.status() != SellerStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Votre boutique n'est pas active"
            );
        }
    }
}