package tn.esprit.marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import tn.esprit.marketplace.config.OpenApiConfig;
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

@Tag(name = "Products", description = "Public product catalog, recommendations, and seller product management")
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final SellerService sellerService;

    @Operation(summary = "Create a product", description = "Requires role SELLER and an ACTIVE shop owned by the authenticated user.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Product created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role SELLER required or shop not owned/active"),
            @ApiResponse(responseCode = "404", description = "Seller or category not found")
    })
    @PostMapping
    public ResponseEntity<ProductResponse> create(
            @Valid @RequestBody ProductRequest request,
            JwtAuthenticationToken authentication) {

        verifySeller(request.sellerId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.create(request));
    }

    @Operation(summary = "List catalog products", description = "Public endpoint supporting optional category, seller, animal, and text search filters.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Matching products returned")
    })
    @GetMapping
    public List<ProductResponse> findAll(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) TargetAnimal targetAnimal,
            @RequestParam(required = false) String search) {
        return productService.findAll(categoryId, sellerId, targetAnimal, search);
    }

    @Operation(summary = "Get product by ID", description = "Public endpoint returning a single product.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product found"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @GetMapping("/{id}")
    public ProductResponse findById(@PathVariable Long id) {
        return productService.findById(id);
    }

    @Operation(summary = "Get product recommendations for an animal", description = "Requires role BUYER, SELLER, or ADMIN.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recommendations returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Insufficient role"),
            @ApiResponse(responseCode = "503", description = "External service unavailable")
    })
    @GetMapping("/recommendations/{animalId}")
    public AnimalRecommendationResponse recommendForAnimal(
            @PathVariable Long animalId,
            @RequestParam(required = false) TargetAnimal targetAnimal) {
        return productService.recommendForAnimal(animalId, targetAnimal);
    }

    @Operation(summary = "Update a product", description = "Requires role SELLER and ownership of the product's ACTIVE shop.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Not owner or shop not active"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @PutMapping("/{id}")
    public ProductResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request,
            JwtAuthenticationToken authentication) {

        ProductResponse product = productService.findById(id);

        verifySeller(product.sellerId(), authentication);

        return productService.update(id, request);
    }

    @Operation(summary = "Delete a product", description = "Requires role SELLER and ownership of the product's ACTIVE shop.")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product deleted"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Not owner or shop not active"),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "409", description = "Product referenced by existing records")
    })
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