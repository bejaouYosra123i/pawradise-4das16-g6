package tn.esprit.marketplace.messaging;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.marketplace.config.RabbitConfig;
import tn.esprit.marketplace.entity.Coupon;
import tn.esprit.marketplace.repository.CouponRepository;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AdoptionCompletedListener {

    private static final Logger log = LoggerFactory.getLogger(AdoptionCompletedListener.class);

    private final CouponRepository couponRepository;

    @Transactional
    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onAdoptionCompleted(AdoptionCompletedEvent event) {
        log.info("AdoptionCompleted recu : {}", event);

        if (event.candidatureId() != null && couponRepository.existsByCandidatureId(event.candidatureId())) {
            log.info("Doublon ignore : coupon deja genere pour candidatureId={}", event.candidatureId());
            return;
        }

        Coupon coupon = new Coupon();
        coupon.setCode("WELCOME-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        coupon.setUserId(event.idCandidat() != null ? event.idCandidat() : "adoptant-inconnu");
        coupon.setCandidatureId(event.candidatureId());
        coupon.setDiscountPercent(15);

        Coupon saved = couponRepository.save(coupon);
        log.info("NOUVELLE NOTIFICATION -> Coupon bienvenue {} (-{}%, valable jusqu'au {}) cree pour {}",
                saved.getCode(), saved.getDiscountPercent(), saved.getExpiresAt(), saved.getUserId());
    }
}