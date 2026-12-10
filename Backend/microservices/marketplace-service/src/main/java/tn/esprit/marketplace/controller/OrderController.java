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

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createDirect(request));
    }

    @PostMapping("/adoption-kit")
    public ResponseEntity<OrderResponse> createAdoptionKit(@Valid @RequestBody AdoptionKitOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createAdoptionKitOrder(request));
    }

    @PostMapping("/campaign")
    public ResponseEntity<OrderResponse> createCampaignOrder(@Valid @RequestBody CampaignOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createCampaignOrder(request));
    }

    @PostMapping("/rescue-supplies")
    public ResponseEntity<OrderResponse> createRescueSuppliesOrder(@Valid @RequestBody RescueSuppliesOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createRescueSuppliesOrder(request));
    }

    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @GetMapping("/user/{userId}")
    public List<OrderResponse> findByUser(@PathVariable String userId) {
        return orderService.findByUser(userId);
    }

    @GetMapping("/seller/{sellerId}")
    public List<OrderResponse> findBySeller(@PathVariable Long sellerId) {
        return orderService.findBySeller(sellerId);
    }

    @GetMapping("/campaign/{campaignId}")
    public List<OrderResponse> findByCampaign(@PathVariable String campaignId) {
        return orderService.findByCampaign(campaignId);
    }

    @PutMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id) {
        return orderService.cancel(id);
    }
}