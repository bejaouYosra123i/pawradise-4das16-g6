package tn.esprit.marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.marketplace.entity.SellerNotification;

import java.util.List;

public interface SellerNotificationRepository extends JpaRepository<SellerNotification, Long> {
    List<SellerNotification> findBySellerIdOrderByCreatedAtDesc(Long sellerId);
}
