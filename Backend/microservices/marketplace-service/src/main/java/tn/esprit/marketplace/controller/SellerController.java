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

@RestController
@RequestMapping("/api/sellers")
@RequiredArgsConstructor
public class SellerController {

    private final SellerService sellerService;
    private final SellerNotificationRepository notificationRepository;

    @PostMapping
    public ResponseEntity<SellerResponse> create(@Valid @RequestBody SellerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sellerService.create(request));
    }

    @GetMapping
    public List<SellerResponse> findAll() {
        return sellerService.findAll();
    }

    @GetMapping("/{id}")
    public SellerResponse findById(@PathVariable Long id) {
        return sellerService.findById(id);
    }

    @PutMapping("/{id}")
    public SellerResponse update(@PathVariable Long id, @Valid @RequestBody SellerRequest request) {
        return sellerService.update(id, request);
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
    public List<SellerNotification> getNotifications(@PathVariable Long id) {
        return notificationRepository.findBySellerIdOrderByCreatedAtDesc(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sellerService.delete(id);
        return ResponseEntity.noContent().build();
    }
}