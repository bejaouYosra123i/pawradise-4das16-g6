package com.pawradise.vetcare.services;

import com.pawradise.vetcare.client.AnimalRescueClient;
import com.pawradise.vetcare.dto.RescueMissionDto;
import com.pawradise.vetcare.dto.RescueRequestDto;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.event.RescueMissionCompletedEvent;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PostRescueCareService {

    private final AppointmentRepository appointmentRepo;
    private final MedicalRecordRepository recordRepo;
    private final AnimalRescueClient rescueClient;

    /** Feature 2 (sync, calls Animal Rescue twice: mission, then its request) */
    @Transactional
    public Appointment scheduleCare(Long missionId) {
        RescueMissionDto mission = fetchMission(missionId);

        if (!"COMPLETED".equals(mission.status())) {
            throw new ConflictException("Mission " + missionId + " is not completed yet (status "
                    + mission.status() + ")");
        }
        if ("ANIMAL_NOT_FOUND".equals(mission.outcome())) {
            throw new ConflictException("Mission " + missionId + " found no animal: nothing to treat");
        }
        if (appointmentRepo.existsByRescueMissionIdAndStatusNot(missionId, AppointmentStatus.CANCELLED)) {
            throw new ConflictException("Care already scheduled for mission " + missionId);
        }
        if (mission.requestId() == null) {
            throw new ConflictException("Mission " + missionId + " is not linked to a rescue request");
        }

        RescueRequestDto req = fetchRequest(mission.requestId());
        if (req.animalId() == null) {
            throw new ConflictException("Rescue request " + req.id() + " is not linked to an animal");
        }

        return createCheckUp(missionId, req.animalId(), mission.outcome(), mission.animalCondition());
    }

    /** Same care, triggered by the event. A redelivered event creates nothing. */
    @Transactional
    public void onMissionCompleted(RescueMissionCompletedEvent e) {
        if (e.missionId() == null || e.animalId() == null || "ANIMAL_NOT_FOUND".equals(e.outcome())) {
            log.warn("RescueMissionCompleted ignored: no animal to treat ({})", e);
            return;
        }
        if (appointmentRepo.existsByRescueMissionIdAndStatusNot(e.missionId(), AppointmentStatus.CANCELLED)) {
            log.info("Care already scheduled for mission {}", e.missionId());
            return;
        }
        createCheckUp(e.missionId(), e.animalId(), e.outcome(), e.animalCondition());
        log.info("Check-up scheduled for animal {} after mission {}", e.animalId(), e.missionId());
    }

    private Appointment createCheckUp(Long missionId, Long animalId, String outcome, String condition) {
        boolean needsVet = "REFERRED_TO_VET".equals(outcome);
        LocalDateTime when = needsVet
                ? LocalDateTime.now().plusHours(2)
                : LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);

        if (!recordRepo.existsByAnimalId(animalId)) {
            MedicalRecord m = new MedicalRecord();
            m.setAnimalId(animalId);
            recordRepo.save(m);
        }

        Appointment a = new Appointment();
        a.setAnimalId(animalId);
        a.setRescueMissionId(missionId);
        a.setDateTime(when);
        a.setStatus(needsVet ? AppointmentStatus.CONFIRMED : AppointmentStatus.SCHEDULED);
        a.setReason("Post-rescue check-up" + (condition == null ? "" : ": " + condition));
        return appointmentRepo.save(a);
    }

    private RescueMissionDto fetchMission(Long id) {
        try {
            return rescueClient.getMission(id);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Rescue mission " + id + " not found in Animal Rescue");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Animal Rescue service is unavailable");
        }
    }

    private RescueRequestDto fetchRequest(Long id) {
        try {
            return rescueClient.getRequest(id);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Rescue request " + id + " not found in Animal Rescue");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Animal Rescue service is unavailable");
        }
    }
}
