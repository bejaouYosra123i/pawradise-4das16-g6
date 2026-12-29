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
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.dto.SellerRequest;
import tn.esprit.marketplace.dto.SellerResponse;
import tn.esprit.marketplace.entity.SellerNotification;
import tn.esprit.marketplace.repository.SellerNotificationRepository;
import tn.esprit.marketplace.service.SellerService;

import java.util.List;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.dto.SellerProfileRequest;
import org.springframework.web.server.ResponseStatusException;

@Tag(name = "Sellers", description = "Shop onboarding, seller profile, stock alerts, and ADMIN moderation")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/sellers")
@RequiredArgsConstructor
public class SellerController {

    private final SellerService sellerService;
    private final SellerNotificationRepository notificationRepository;

    @Operation(summary = "Submit a shop application", description = "Requires role BUYER or SELLER. The shop is created with status PENDING.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Shop application created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Insufficient role"),
            @ApiResponse(responseCode = "409", description = "Shop already exists")
    })
    @PostMapping
    public ResponseEntity<SellerResponse> create(
            @Valid @RequestBody SellerProfileRequest request,
            JwtAuthenticationToken authentication) {

        SellerRequest secureRequest = new SellerRequest(
                authentication.getToken().getSubject(),
                request.shopName(),
                request.email()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sellerService.create(secureRequest));
    }

    @Operation(summary = "List all sellers", description = "Requires role ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sellers returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required")
    })
    @GetMapping
    public List<SellerResponse> findAll() {
        return sellerService.findAll();
    }

    @Operation(summary = "Get seller by ID", description = "Accessible to the shop owner or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Seller found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Seller not found")
    })
    @GetMapping("/{id}")
    public SellerResponse findById(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        return verifyOwner(id, authentication);
    }

    @Operation(summary = "Update seller profile", description = "Accessible to the shop owner or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Seller updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Seller not found")
    })
    @PutMapping("/{id}")
    public SellerResponse update(
            @PathVariable Long id,
            @Valid @RequestBody SellerProfileRequest request,
            JwtAuthenticationToken authentication) {

        SellerResponse seller = verifyOwner(id, authentication);

        return sellerService.update(id, new SellerRequest(
                seller.userId(),
                request.shopName(),
                request.email()
        ));
    }

    @Operation(summary = "Activate a seller shop", description = "Requires role ADMIN. Synchronizes the SELLER realm role in Keycloak.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Shop activated"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "404", description = "Seller not found"),
            @ApiResponse(responseCode = "503", description = "Keycloak admin API unavailable")
    })
    @PutMapping("/{id}/activate")
    public SellerResponse activate(@PathVariable Long id) {
        return sellerService.activate(id);
    }

    @Operation(summary = "Suspend a seller shop", description = "Requires role ADMIN. Removes the SELLER realm role in Keycloak.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Shop suspended"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "404", description = "Seller not found"),
            @ApiResponse(responseCode = "503", description = "Keycloak admin API unavailable")
    })
    @PutMapping("/{id}/suspend")
    public SellerResponse suspend(@PathVariable Long id) {
        return sellerService.suspend(id);
    }

    @Operation(summary = "List stock alert notifications for a seller", description = "Accessible to the shop owner or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notifications returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Seller not found")
    })
    @GetMapping("/{id}/notifications")
    public List<SellerNotification> getNotifications(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        verifyOwner(id, authentication);

        return notificationRepository
                .findBySellerIdOrderByCreatedAtDesc(id);
    }

    @Operation(summary = "Delete a seller", description = "Requires role ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Seller deleted"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "404", description = "Seller not found")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sellerService.delete(id);
        return ResponseEntity.noContent().build();
    }
    private SellerResponse verifyOwner(
            Long id, JwtAuthenticationToken authentication) {

        SellerResponse seller = sellerService.findById(id);

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin && !seller.userId().equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit a cette boutique"
            );
        }

        return seller;
    }

    @Operation(summary = "Get current authenticated user's shop", description = "Requires role BUYER, SELLER, or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Shop found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "404", description = "No shop linked to this user")
    })
    @GetMapping("/me")
    public SellerResponse getMyShop(
            JwtAuthenticationToken authentication) {

        return sellerService.findByUserId(
                authentication.getToken().getSubject());
    }
}