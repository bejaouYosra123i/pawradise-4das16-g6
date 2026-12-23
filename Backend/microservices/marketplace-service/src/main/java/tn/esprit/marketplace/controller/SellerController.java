package tn.esprit.marketplace.controller;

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
import tn.esprit.marketplace.dto.SellerRequest;
import tn.esprit.marketplace.dto.SellerResponse;
import tn.esprit.marketplace.entity.SellerNotification;
import tn.esprit.marketplace.repository.SellerNotificationRepository;
import tn.esprit.marketplace.service.SellerService;

import java.util.List;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.marketplace.dto.SellerProfileRequest;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sellers")
@RequiredArgsConstructor
public class SellerController {

    private final SellerService sellerService;
    private final SellerNotificationRepository notificationRepository;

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
    @GetMapping
    public List<SellerResponse> findAll() {
        return sellerService.findAll();
    }

    @GetMapping("/{id}")
    public SellerResponse findById(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        return verifyOwner(id, authentication);
    }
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
    @PutMapping("/{id}/activate")
    public SellerResponse activate(@PathVariable Long id) {
        return sellerService.activate(id);
    }

    @PutMapping("/{id}/suspend")
    public SellerResponse suspend(@PathVariable Long id) {
        return sellerService.suspend(id);
    }

    @GetMapping("/{id}/notifications")
    public List<SellerNotification> getNotifications(
            @PathVariable Long id,
            JwtAuthenticationToken authentication) {

        verifyOwner(id, authentication);

        return notificationRepository
                .findBySellerIdOrderByCreatedAtDesc(id);
    }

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
    @GetMapping("/me")
    public SellerResponse getMyShop(
            JwtAuthenticationToken authentication) {

        return sellerService.findByUserId(
                authentication.getToken().getSubject());
    }
}