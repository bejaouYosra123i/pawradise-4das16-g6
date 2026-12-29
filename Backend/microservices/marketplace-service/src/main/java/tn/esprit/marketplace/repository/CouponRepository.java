package tn.esprit.marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.marketplace.entity.Coupon;

import java.util.List;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
    boolean existsByCandidatureId(String candidatureId);
    List<Coupon> findByUserIdOrderByCreatedAtDesc(String userId);
}
