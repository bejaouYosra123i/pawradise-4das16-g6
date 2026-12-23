
package tn.esprit.marketplace.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.dto.DeliveryResponse;
import tn.esprit.marketplace.dto.DeliveryStatusRequest;
import tn.esprit.marketplace.service.DeliveryService;
import tn.esprit.marketplace.service.OrderService;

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

    @GetMapping("/tracking/{trackingNumber}")
    public DeliveryResponse findByTracking(
            @PathVariable String trackingNumber,
            JwtAuthenticationToken authentication) {

        DeliveryResponse delivery =
                deliveryService.findByTracking(trackingNumber);

        verifyOwner(delivery.orderId(), authentication);

        return delivery;
    }

    @GetMapping("/orders/{orderId}")
    public DeliveryResponse findByOrder(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication);

        return deliveryService.findByOrder(orderId);
    }

    @PutMapping("/orders/{orderId}/status")
    public DeliveryResponse updateStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody DeliveryStatusRequest request) {

        return deliveryService.updateStatus(
                orderId, request.status());
    }
}
