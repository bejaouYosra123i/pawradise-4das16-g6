package com.pawradise.vetcare.services;

import com.pawradise.vetcare.dto.VaccinationStatusResponse;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.event.VaccinationEventPublisher;
import com.pawradise.vetcare.event.VaccineDueEvent;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Feature 7 (async): daily scan, publishes VaccineDue for animals with overdue vaccines */
@Slf4j
@Service
@RequiredArgsConstructor
public class VaccineReminderService {

    private final MedicalRecordRepository recordRepo;
    private final VaccinationService vaccinationService;
    private final VaccinationEventPublisher publisher;
    private final Map<Long, LocalDate> lastNotifiedOn = new ConcurrentHashMap<>();

    @Scheduled(cron = "${vetcare.reminders.cron:0 0 8 * * *}")
    public void runDaily() {
        int n = publishReminders(false);
        log.info("Daily vaccine reminder run: {} reminder(s) published", n);
    }

    public int publishReminders() {
        return publishReminders(false);
    }

    public int publishReminders(boolean force) {
        LocalDate today = LocalDate.now();
        int count = 0;
        for (MedicalRecord record : recordRepo.findAll()) {
            Long animalId = record.getAnimalId();
            if (!force && today.equals(lastNotifiedOn.get(animalId))) {
                continue;
            }
            VaccinationStatusResponse status = vaccinationService.status(animalId);
            if (!status.overdueVaccines().isEmpty()) {
                publisher.publishDue(new VaccineDueEvent(animalId, status.overdueVaccines(), today));
                lastNotifiedOn.put(animalId, today);
                count++;
            }
        }
        return count;
    }
}
