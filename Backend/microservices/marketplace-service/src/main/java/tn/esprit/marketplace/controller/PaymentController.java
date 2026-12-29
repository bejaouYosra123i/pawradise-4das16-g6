
package tn.esprit.marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.dto.PaymentResponse;
import tn.esprit.marketplace.service.PaymentService;
import tn.esprit.marketplace.service.OrderService;

@Tag(name = "Payments", description = "Simulated order payments and payment lookup")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final OrderService orderService;

    private void verifyOwner(Long orderId,
                             JwtAuthenticationToken authentication,
                             boolean allowAdmin) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (allowAdmin && isAdmin) {
            return;
        }

        String userId = orderService.findById(orderId).userId();

        if (!userId.equals(authentication.getToken().getSubject())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cette commande ne vous appartient pas"
            );
        }
    }

    @Operation(summary = "Pay for an order", description = "Requires role BUYER or SELLER owning the order.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment processed"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Order belongs to another user"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order already paid or cancelled")
    })
    @PostMapping("/orders/{orderId}/pay")
    public PaymentResponse pay(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication, false);
        return paymentService.pay(orderId);
    }

    @Operation(summary = "Get payment details for an order", description = "Accessible to the order owner (BUYER/SELLER) or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Payment not found")
    })
    @GetMapping("/orders/{orderId}")
    public PaymentResponse findByOrder(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication, true);
        return paymentService.findByOrder(orderId);
    }
}
