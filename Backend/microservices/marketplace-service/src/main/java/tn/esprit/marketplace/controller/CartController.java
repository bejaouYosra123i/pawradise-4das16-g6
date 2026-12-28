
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.config.OpenApiConfig;
import tn.esprit.marketplace.dto.CartItemRequest;
import tn.esprit.marketplace.dto.CartResponse;
import tn.esprit.marketplace.dto.CheckoutRequest;
import tn.esprit.marketplace.dto.OrderResponse;
import tn.esprit.marketplace.service.CartService;
import tn.esprit.marketplace.service.OrderService;

@Tag(name = "Cart", description = "Buyer shopping cart and checkout operations (BUYER/SELLER)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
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

    @Operation(summary = "Get user's active cart", description = "Requires role BUYER or SELLER matching the authenticated JWT subject.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cart returned"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Insufficient role or accessing another user's cart")
    })
    @GetMapping("/{userId}")
    public CartResponse getCart(
            @PathVariable String userId,
            JwtAuthenticationToken authentication) {

        return cartService.getCart(
                verifyUser(userId, authentication));
    }

    @Operation(summary = "Add an item to the cart", description = "Increments quantity if the product is already in the cart.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cart updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "409", description = "Insufficient stock")
    })
    @PostMapping("/{userId}/items")
    public CartResponse addItem(
            @PathVariable String userId,
            @Valid @RequestBody CartItemRequest request,
            JwtAuthenticationToken authentication) {

        return cartService.addItem(
                verifyUser(userId, authentication), request);
    }

    @Operation(summary = "Remove an item from the cart")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item removed"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Cart item not found")
    })
    @DeleteMapping("/{userId}/items/{itemId}")
    public CartResponse removeItem(
            @PathVariable String userId,
            @PathVariable Long itemId,
            JwtAuthenticationToken authentication) {

        return cartService.removeItem(
                verifyUser(userId, authentication), itemId);
    }

    @Operation(summary = "Checkout cart into an order")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", description = "Validation error or empty cart"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "409", description = "Stock conflict or insufficient stock")
    })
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
