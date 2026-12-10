package com.pawradise.vetcare.services;

import com.pawradise.vetcare.client.AdoptionClient;
import com.pawradise.vetcare.client.AnimalRescueClient;
import com.pawradise.vetcare.dto.AnnonceDto;
import com.pawradise.vetcare.dto.ClearanceReport;
import com.pawradise.vetcare.dto.RescueMissionDto;
import com.pawradise.vetcare.dto.VaccinationStatusResponse;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdoptionClearanceService {

    private final AdoptionClient adoptionClient;
    private final AnimalRescueClient rescueClient;
    private final MedicalRecordRepository recordRepo;
    private final AppointmentRepository appointmentRepo;
    private final VaccinationService vaccinationService;

    /** Feature 3 (sync, calls Adoption + Animal Rescue) */
    @Transactional(readOnly = true)
    public ClearanceReport evaluate(Long annonceId) {
        AnnonceDto annonce = fetchAnnonce(annonceId);
        Long animalId = parseAnimalId(annonce);

        List<String> blockers = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!annonce.disponible()) {
            blockers.add("Adoption listing is closed");
        }

        Optional<MedicalRecord> record = recordRepo.findByAnimalId(animalId);
        if (record.isEmpty()) {
            blockers.add("No medical record for the animal");
        } else {
            String chronic = record.get().getChronicConditions();
            if (chronic != null && !chronic.isBlank()) {
                warnings.add("Chronic conditions on file: " + chronic);
            }
            VaccinationStatusResponse vs = vaccinationService.status(animalId);
            if (!vs.upToDate()) {
                blockers.add(vs.vaccinations().isEmpty()
                        ? "No vaccination on file"
                        : "Overdue vaccines: " + vs.overdueVaccines());
            }
        }

        List<Appointment> appointments = appointmentRepo.findByAnimalId(animalId);
        boolean pending = appointments.stream().anyMatch(a ->
                a.getStatus() == AppointmentStatus.SCHEDULED || a.getStatus() == AppointmentStatus.CONFIRMED);
        if (pending) {
            blockers.add("A vet appointment is still pending");
        }

        Optional<Long> missionId = appointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .map(Appointment::getRescueMissionId)
                .filter(id -> id != null)
                .findFirst();
        if (missionId.isEmpty()) {
            warnings.add("No rescue mission linked to this animal");
        } else {
            RescueMissionDto mission = fetchMission(missionId.get());
            if (!"COMPLETED".equals(mission.status())) {
                blockers.add("Rescue mission " + mission.id() + " is not completed");
            } else if (!Boolean.TRUE.equals(mission.readyForAdoption())) {
                blockers.add("Animal Rescue has not marked the animal ready for adoption");
            }
        }

        return new ClearanceReport(animalId, annonceId, blockers.isEmpty(), blockers, warnings);
    }

    private Long parseAnimalId(AnnonceDto annonce) {
        try {
            return Long.parseLong(annonce.idAnimal());
        } catch (NumberFormatException | NullPointerException e) {
            throw new ConflictException("Adoption listing " + annonce.id()
                    + " has a non-numeric animal id: " + annonce.idAnimal());
        }
    }

    private AnnonceDto fetchAnnonce(Long id) {
        try {
            return adoptionClient.getAnnonce(id);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Adoption listing " + id + " not found");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Adoption service is unavailable");
        }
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
}
