package tn.esprit.marketplace.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.marketplace.entity.Coupon;
import tn.esprit.marketplace.repository.CouponRepository;

import java.util.List;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponRepository couponRepository;

    @GetMapping
    public List<Coupon> findAll() {
        return couponRepository.findAll();
    }

    @GetMapping("/user/{userId}")
    public List<Coupon> findByUser(@PathVariable String userId) {
        return couponRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}
