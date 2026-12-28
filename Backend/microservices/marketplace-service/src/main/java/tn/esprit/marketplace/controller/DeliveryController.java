
package tn.esprit.marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.dto.DeliveryResponse;
import tn.esprit.marketplace.dto.DeliveryStatusRequest;
import tn.esprit.marketplace.service.DeliveryService;
import tn.esprit.marketplace.service.OrderService;

@Tag(name = "Deliveries", description = "Parcel tracking and ADMIN delivery status updates")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/deliveries")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final OrderService orderService;

    private void verifyOwner(
            Long orderId,
            JwtAuthenticationToken authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (isAdmin) {
            return;
        }

        String userId = orderService.findById(orderId).userId();

        if (!userId.equals(authentication.getToken().getSubject())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit a cette livraison"
            );
        }
    }

    @Operation(summary = "Track delivery by tracking number", description = "Accessible to the order owner (BUYER/SELLER) or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Delivery found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Delivery not found")
    })
    @GetMapping("/tracking/{trackingNumber}")
    public DeliveryResponse findByTracking(
            @PathVariable String trackingNumber,
            JwtAuthenticationToken authentication) {

        DeliveryResponse delivery =
                deliveryService.findByTracking(trackingNumber);

        verifyOwner(delivery.orderId(), authentication);

        return delivery;
    }

    @Operation(summary = "Get delivery by order ID", description = "Accessible to the order owner (BUYER/SELLER) or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Delivery found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Delivery not found")
    })
    @GetMapping("/orders/{orderId}")
    public DeliveryResponse findByOrder(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication);

        return deliveryService.findByOrder(orderId);
    }

    @Operation(summary = "Update delivery status", description = "Requires role ADMIN. Publishes order.delivered event on RabbitMQ when set to DELIVERED.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Delivery status updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "404", description = "Delivery not found")
    })
    @PutMapping("/orders/{orderId}/status")
    public DeliveryResponse updateStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody DeliveryStatusRequest request) {

        return deliveryService.updateStatus(
                orderId, request.status());
    }
}
