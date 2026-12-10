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

/** Feature 7 (async): daily scan, publishes VaccineDue for animals with overdue vaccines */
@Slf4j
@Service
@RequiredArgsConstructor
public class VaccineReminderService {

    private final MedicalRecordRepository recordRepo;
    private final VaccinationService vaccinationService;
    private final VaccinationEventPublisher publisher;

    @Scheduled(cron = "${vetcare.reminders.cron:0 0 8 * * *}")
    public void runDaily() {
        int n = publishReminders();
        log.info("Daily vaccine reminder run: {} reminder(s) published", n);
    }

    public int publishReminders() {
        int count = 0;
        for (MedicalRecord record : recordRepo.findAll()) {
            VaccinationStatusResponse status = vaccinationService.status(record.getAnimalId());
            if (!status.overdueVaccines().isEmpty()) {
                publisher.publishDue(new VaccineDueEvent(
                        record.getAnimalId(), status.overdueVaccines(), LocalDate.now()));
                count++;
            }
        }
        return count;
    }
}
