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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.dto.AdoptionKitOrderRequest;
import tn.esprit.marketplace.dto.CampaignOrderRequest;
import tn.esprit.marketplace.dto.OrderRequest;
import tn.esprit.marketplace.dto.OrderResponse;
import tn.esprit.marketplace.dto.RescueSuppliesOrderRequest;
import tn.esprit.marketplace.service.OrderService;

import java.util.List;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.service.SellerService;
import tn.esprit.marketplace.dto.SellerResponse;
import tn.esprit.marketplace.dto.SellerOrderResponse;
import tn.esprit.marketplace.dto.OrderItemResponse;
import java.math.BigDecimal;

@Tag(name = "Orders", description = "Buyer orders, seller sales, adoption kits, rescue supplies, and campaign orders")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final SellerService sellerService;

    @Operation(summary = "Create a direct order", description = "Requires role BUYER, SELLER, or RESCUE_SERVICE.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Forbidden user or team identifier"),
            @ApiResponse(responseCode = "409", description = "Insufficient stock")
    })
    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @Valid @RequestBody OrderRequest request,
            JwtAuthenticationToken authentication) {

        boolean isRescueService = authentication
                .getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority()
                        .equals("ROLE_RESCUE_SERVICE"));

        if (isRescueService) {

            if (!request.userId().matches("RESCUE-TEAM-[0-9]+")) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Identifiant equipe invalide");
            }

        } else if (!request.userId().equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Identifiant utilisateur interdit");
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createDirect(request));
    }

    @Operation(summary = "Create an adoption welcome kit order", description = "Requires role BUYER or SELLER.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "503", description = "Adoption service unavailable")
    })
    @PostMapping("/adoption-kit")
    public ResponseEntity<OrderResponse> createAdoptionKit(
            @Valid @RequestBody AdoptionKitOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createAdoptionKitOrder(request));
    }

    @Operation(summary = "Create a campaign-funded order", description = "Requires role ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "503", description = "Donation service unavailable")
    })
    @PostMapping("/campaign")
    public ResponseEntity<OrderResponse> createCampaignOrder(
            @Valid @RequestBody CampaignOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createCampaignOrder(request));
    }

    @Operation(summary = "Create a rescue supplies order", description = "Requires role ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role ADMIN required"),
            @ApiResponse(responseCode = "503", description = "Animal Rescue service unavailable")
    })
    @PostMapping("/rescue-supplies")
    public ResponseEntity<OrderResponse> createRescueSuppliesOrder(
            @Valid @RequestBody RescueSuppliesOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createRescueSuppliesOrder(request));
    }

    @Operation(summary = "Get order by ID", description = "Requires role BUYER or SELLER owning the order.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Order belongs to another user"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    @GetMapping("/{id}")
    public OrderResponse findById(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        return verifyOrder(id, authentication);
    }

    @Operation(summary = "List orders for a user", description = "Requires role BUYER or SELLER matching the authenticated JWT subject.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied")
    })
    @GetMapping("/user/{userId}")
    public List<OrderResponse> findByUser(
            @PathVariable String userId,
            JwtAuthenticationToken authentication) {

        if (!userId.equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit"
            );
        }

        return orderService.findByUser(userId);
    }

    @Operation(summary = "List sales orders for a seller", description = "Requires role SELLER owning the shop.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Seller orders returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Seller not found")
    })
    @GetMapping("/seller/{sellerId}")
    public List<SellerOrderResponse> findBySeller(
            @PathVariable Long sellerId,
            JwtAuthenticationToken authentication) {

        SellerResponse seller =
                sellerService.findById(sellerId);

        if (!seller.userId().equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit aux ventes");
        }

        return orderService.findBySeller(sellerId)
                .stream()
                .map(order -> {

                    List<OrderItemResponse> items =
                            order.items().stream()
                                    .filter(item ->
                                            sellerId.equals(item.sellerId()))
                                    .toList();

                    BigDecimal grossAmount = items.stream()
                            .map(OrderItemResponse::subtotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    return new SellerOrderResponse(
                            order.id(),
                            order.status(),
                            order.createdAt(),
                            grossAmount,
                            items
                    );
                })
                .toList();
    }

    @Operation(summary = "List orders linked to a donation campaign", description = "Requires role DONATION_SERVICE or ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Campaign orders returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Role DONATION_SERVICE or ADMIN required")
    })
    @GetMapping("/campaign/{campaignId}")
    public List<OrderResponse> findByCampaign(@PathVariable String campaignId) {
        return orderService.findByCampaign(campaignId);
    }

    @Operation(summary = "Cancel an order", description = "Requires role BUYER or SELLER owning the order.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order cancelled"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order cannot be cancelled in its current status")
    })
    @PutMapping("/{id}/cancel")
    public OrderResponse cancel(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        verifyOrder(id, authentication);

        return orderService.cancel(id);
    }
    private OrderResponse verifyOrder(
            Long id,
            JwtAuthenticationToken authentication) {

        OrderResponse order = orderService.findById(id);

        if (!order.userId().equals(
                authentication.getToken().getSubject())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cette commande ne vous appartient pas"
            );
        }

        return order;
    }
    private void verifyUser(
            String userId,
            JwtAuthenticationToken authentication) {

        if (!authentication.getToken().getSubject().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Identifiant utilisateur interdit");
        }
    }
}