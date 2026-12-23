
package tn.esprit.marketplace.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.dto.CartItemRequest;
import tn.esprit.marketplace.dto.CartResponse;
import tn.esprit.marketplace.dto.CheckoutRequest;
import tn.esprit.marketplace.dto.OrderResponse;
import tn.esprit.marketplace.service.CartService;
import tn.esprit.marketplace.service.OrderService;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final OrderService orderService;

    private String verifyUser(
            String userId,
            JwtAuthenticationToken authentication) {

        String currentUserId =
                authentication.getToken().getSubject();

        if (!currentUserId.equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interdit a ce panier"
            );
        }

        return currentUserId;
    }

    @GetMapping("/{userId}")
    public CartResponse getCart(
            @PathVariable String userId,
            JwtAuthenticationToken authentication) {

        return cartService.getCart(
                verifyUser(userId, authentication));
    }

    @PostMapping("/{userId}/items")
    public CartResponse addItem(
            @PathVariable String userId,
            @Valid @RequestBody CartItemRequest request,
            JwtAuthenticationToken authentication) {

        return cartService.addItem(
                verifyUser(userId, authentication), request);
    }

    @DeleteMapping("/{userId}/items/{itemId}")
    public CartResponse removeItem(
            @PathVariable String userId,
            @PathVariable Long itemId,
            JwtAuthenticationToken authentication) {

        return cartService.removeItem(
                verifyUser(userId, authentication), itemId);
    }

    @PostMapping("/{userId}/checkout")
    public ResponseEntity<OrderResponse> checkout(
            @PathVariable String userId,
            @Valid @RequestBody CheckoutRequest request,
            JwtAuthenticationToken authentication) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.checkout(
                        verifyUser(userId, authentication),
                        request));
    }
}
