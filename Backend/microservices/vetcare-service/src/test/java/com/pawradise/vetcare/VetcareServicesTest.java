package com.pawradise.vetcare;

import com.pawradise.vetcare.client.AdoptionClient;
import com.pawradise.vetcare.client.AnimalRescueClient;
import com.pawradise.vetcare.client.DonationClient;
import com.pawradise.vetcare.client.MarketplaceClient;
import com.pawradise.vetcare.dto.*;
import com.pawradise.vetcare.entities.*;
import com.pawradise.vetcare.event.*;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import com.pawradise.vetcare.repositories.VaccinationRepository;
import com.pawradise.vetcare.services.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VetcareServicesTest {

    @Mock AppointmentRepository appointmentRepo;
    @Mock MedicalRecordRepository recordRepo;
    @Mock VaccinationRepository vaccinationRepo;
    @Mock AnimalRescueClient rescueClient;
    @Mock AdoptionClient adoptionClient;
    @Mock MarketplaceClient marketplaceClient;
    @Mock DonationClient donationClient;
    @Mock VaccinationEventPublisher publisher;

    @InjectMocks AppointmentService appointmentService;
    @InjectMocks PostRescueCareService postRescueCareService;
    @InjectMocks TreatmentEstimateService treatmentEstimateService;
    @InjectMocks VaccinationService vaccinationService;
    @InjectMocks AdoptionCompletedListener adoptionCompletedListener;

    @Test
    void bookFromRescueRequest_highUrgencyConfirmsAndOpensRecord() {
        when(rescueClient.getRequest(1L)).thenReturn(
                new RescueRequestDto(1L, 10L, "DOG", "HIGH", 90, "OPEN"));
        when(appointmentRepo.existsByAnimalIdAndDateTimeBetweenAndStatusNot(anyLong(), any(), any(), any()))
                .thenReturn(false);
        when(recordRepo.existsByAnimalId(10L)).thenReturn(false);
        when(appointmentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Appointment appt = appointmentService.bookFromRescueRequest(
                new AppointmentRequest(1L, 5L, LocalDateTime.now().plusDays(3), "Limping"));

        assertEquals(AppointmentStatus.CONFIRMED, appt.getStatus());
        assertTrue(appt.getReason().startsWith("[HIGH]"));
        verify(recordRepo).save(any(MedicalRecord.class));
    }

    @Test
    void postRescueCare_rejectsNullRequestIdAndAllowsRescheduleAfterCancel() {
        when(rescueClient.getMission(5L)).thenReturn(
                new RescueMissionDto(5L, "COMPLETED", "REFERRED_TO_VET", false, "Fever", null));
        when(appointmentRepo.existsByRescueMissionIdAndStatusNot(5L, AppointmentStatus.CANCELLED))
                .thenReturn(false);

        assertThrows(ConflictException.class, () -> postRescueCareService.scheduleCare(5L));
    }

    @Test
    void adoptionClearance_ignoresCancelledAppointmentMissionAndChecksOverdueVaccines() {
        VaccinationService vacService = new VaccinationService(vaccinationRepo, recordRepo, publisher);
        AdoptionClearanceService clearance = new AdoptionClearanceService(
                adoptionClient, rescueClient, recordRepo, appointmentRepo, vacService);

        MedicalRecord rec = new MedicalRecord();
        rec.setAnimalId(10L);
        rec.setChronicConditions("Mild asthma");

        Vaccination expired = new Vaccination();
        expired.setId(1L);
        expired.setVaccineName("Rabies");
        expired.setAdministeredAt(LocalDate.now().minusYears(2));
        expired.setNextDueDate(LocalDate.now().minusDays(5));
        expired.setMedicalRecord(rec);

        Appointment cancelled = new Appointment();
        cancelled.setAnimalId(10L);
        cancelled.setRescueMissionId(99L);
        cancelled.setStatus(AppointmentStatus.CANCELLED);

        when(adoptionClient.getAnnonce(2L)).thenReturn(new AnnonceDto(2L, "10", "shelter-1", true));
        when(recordRepo.findByAnimalId(10L)).thenReturn(Optional.of(rec));
        when(vaccinationRepo.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(10L))
                .thenReturn(List.of(expired));
        when(appointmentRepo.findByAnimalId(10L)).thenReturn(List.of(cancelled));

        ClearanceReport report = clearance.evaluate(2L);

        assertFalse(report.cleared());
        assertTrue(report.blockers().stream().anyMatch(b -> b.contains("Rabies")));
        assertTrue(report.warnings().stream().anyMatch(w -> w.contains("No rescue mission")));
        verifyNoInteractions(rescueClient);
    }

    @Test
    void treatmentEstimate_usesRemainingBudgetAfterSpentAmount() {
        when(recordRepo.existsByAnimalId(10L)).thenReturn(true);
        when(marketplaceClient.search("Amox")).thenReturn(List.of(
                new ProductDto(1L, "Amox Generic", new BigDecimal("30.00"), 5, true)));
        when(donationClient.campaigns("ACTIVE", "shelter-1")).thenReturn(new CampaignPage(List.of(
                new CampaignDto("Vet Fund", new BigDecimal("500"), new BigDecimal("200"),
                        new BigDecimal("150"), "TND", "ACTIVE"))));

        TreatmentEstimate estimate = treatmentEstimateService.estimate(
                new TreatmentEstimateRequest(10L, "shelter-1",
                        List.of(new TreatmentEstimateRequest.Item("Amox", 2))));

        assertEquals(new BigDecimal("60.00"), estimate.totalCost());
        assertEquals(new BigDecimal("50"), estimate.availableFunds());
        assertFalse(estimate.feasible());
        assertEquals(new BigDecimal("10.00"), estimate.shortfall());
    }

    @Test
    void vaccinationAdd_rejectsInvalidDatesAndPublishesEvent() {
        assertThrows(ConflictException.class, () -> vaccinationService.add(
                new VaccinationRequest(10L, "Rabies", "CORE", "B1",
                        LocalDate.now(), LocalDate.now().minusDays(1))));

        MedicalRecord rec = new MedicalRecord();
        rec.setAnimalId(10L);
        when(recordRepo.findByAnimalId(10L)).thenReturn(Optional.of(rec));
        when(vaccinationRepo.existsByMedicalRecordAnimalIdAndVaccineNameIgnoreCaseAndAdministeredAt(
                eq(10L), eq("Rabies"), any())).thenReturn(false);
        when(vaccinationRepo.save(any())).thenAnswer(inv -> {
            Vaccination v = inv.getArgument(0);
            v.setId(42L);
            return v;
        });

        VaccinationResponse res = vaccinationService.add(new VaccinationRequest(
                10L, " Rabies ", "CORE", "B1", LocalDate.now(), LocalDate.now().plusYears(1)));

        assertEquals("Rabies", res.vaccineName());
        verify(publisher).publishAdded(any(Vaccination.class));
    }

    @Test
    void adoptionCompletedListener_schedules14DayFollowUpIdempotently() {
        when(recordRepo.existsByAnimalId(10L)).thenReturn(true);
        when(appointmentRepo.existsByAnimalIdAndDateTimeBetweenAndStatusNot(anyLong(), any(), any(), any()))
                .thenReturn(false);

        LocalDate adoptionDate = LocalDate.now();
        adoptionCompletedListener.onAdoptionCompleted(
                new AdoptionCompletedEvent(2L, 7L, "10", "shelter-1", "42", adoptionDate));

        ArgumentCaptor<Appointment> captor = ArgumentCaptor.forClass(Appointment.class);
        verify(appointmentRepo).save(captor.capture());
        assertEquals(10L, captor.getValue().getAnimalId());
        assertEquals(42L, captor.getValue().getOwnerId());
        assertEquals(adoptionDate.plusDays(14).atTime(10, 0), captor.getValue().getDateTime());
    }

    @Test
    void vaccineReminder_deduplicatesWithinSameDayUnlessForced() {
        MedicalRecord rec = new MedicalRecord();
        rec.setAnimalId(10L);
        Vaccination expired = new Vaccination();
        expired.setId(1L);
        expired.setVaccineName("Parvo");
        expired.setAdministeredAt(LocalDate.now().minusYears(1));
        expired.setNextDueDate(LocalDate.now().minusDays(2));
        expired.setMedicalRecord(rec);

        when(recordRepo.findAll()).thenReturn(List.of(rec));
        when(recordRepo.findByAnimalId(10L)).thenReturn(Optional.of(rec));
        when(vaccinationRepo.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(10L))
                .thenReturn(List.of(expired));

        VaccinationService vacService = new VaccinationService(vaccinationRepo, recordRepo, publisher);
        VaccineReminderService reminderService = new VaccineReminderService(recordRepo, vacService, publisher);

        assertEquals(1, reminderService.publishReminders(false));
        assertEquals(0, reminderService.publishReminders(false));
        assertEquals(1, reminderService.publishReminders(true));
        verify(publisher, times(2)).publishDue(any(VaccineDueEvent.class));
    }
}
