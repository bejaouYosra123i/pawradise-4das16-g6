package com.pawradise.vetcare.event;

import com.pawradise.vetcare.config.RabbitConfig;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Feature 5 (async): react to AdoptionCompleted by scheduling a post-adoption follow-up */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdoptionCompletedListener {

    private final MedicalRecordRepository recordRepo;
    private final AppointmentRepository appointmentRepo;

    @RabbitListener(queues = RabbitConfig.ADOPTION_QUEUE)
    @Transactional
    public void onAdoptionCompleted(AdoptionCompletedEvent e) {
        Long animalId = toLong(e.idAnimal());
        if (animalId == null) {
            log.warn("AdoptionCompleted ignored: non-numeric animal id '{}'", e.idAnimal());
            return;
        }
        if (!recordRepo.existsByAnimalId(animalId)) {
            log.warn("AdoptionCompleted ignored: no medical record for animal {}", animalId);
            return;
        }

        LocalDate day = e.dateAdoption() != null ? e.dateAdoption() : LocalDate.now();
        LocalDateTime when = day.plusDays(14).atTime(10, 0);
        if (when.isBefore(LocalDateTime.now())) {
            when = LocalDate.now().plusDays(1).atTime(10, 0);
        }

        // idempotence: a redelivered event must not create a second follow-up
        boolean exists = appointmentRepo.existsByAnimalIdAndDateTimeBetweenAndStatusNot(
                animalId, when.minusMinutes(30), when.plusMinutes(30), AppointmentStatus.CANCELLED);
        if (exists) {
            log.info("AdoptionCompleted: follow-up already planned for animal {}", animalId);
            return;
        }

        Appointment a = new Appointment();
        a.setAnimalId(animalId);
        a.setOwnerId(toLong(e.idCandidat()));
        a.setDateTime(when);
        a.setStatus(AppointmentStatus.SCHEDULED);
        a.setReason("Post-adoption follow-up (adoption " + e.candidatureId() + ")");
        appointmentRepo.save(a);
        log.info("Follow-up scheduled for animal {} on {}", animalId, when);
    }

    private Long toLong(String s) {
        try {
            return s == null ? null : Long.parseLong(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
