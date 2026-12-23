
package tn.esprit.marketplace.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.dto.PaymentResponse;
import tn.esprit.marketplace.service.PaymentService;
import tn.esprit.marketplace.service.OrderService;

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

    @PostMapping("/orders/{orderId}/pay")
    public PaymentResponse pay(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication, false);
        return paymentService.pay(orderId);
    }

    @GetMapping("/orders/{orderId}")
    public PaymentResponse findByOrder(
            @PathVariable Long orderId,
            JwtAuthenticationToken authentication) {

        verifyOwner(orderId, authentication, true);
        return paymentService.findByOrder(orderId);
    }
}
