package tn.esprit.marketplace.controller;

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
import tn.esprit.marketplace.service.SellerService;
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final SellerService sellerService;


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


    @PostMapping("/adoption-kit")
    public ResponseEntity<OrderResponse> createAdoptionKit(
            @Valid @RequestBody AdoptionKitOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createAdoptionKitOrder(request));
    }

    @PostMapping("/campaign")
    public ResponseEntity<OrderResponse> createCampaignOrder(
            @Valid @RequestBody CampaignOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createCampaignOrder(request));
    }

    @PostMapping("/rescue-supplies")
    public ResponseEntity<OrderResponse> createRescueSuppliesOrder(
            @Valid @RequestBody RescueSuppliesOrderRequest request,
            JwtAuthenticationToken authentication) {

        verifyUser(request.userId(), authentication);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createRescueSuppliesOrder(request));
    }

    @GetMapping("/{id}")
    public OrderResponse findById(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        return verifyOrder(id, authentication);
    }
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


    @GetMapping("/campaign/{campaignId}")
    public List<OrderResponse> findByCampaign(@PathVariable String campaignId) {
        return orderService.findByCampaign(campaignId);
    }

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