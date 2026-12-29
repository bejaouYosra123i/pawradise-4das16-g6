package com.pawradise.vetcare.services;

import com.pawradise.vetcare.dto.VaccinationRequest;
import com.pawradise.vetcare.dto.VaccinationResponse;
import com.pawradise.vetcare.dto.VaccinationStatusResponse;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.entities.Vaccination;
import com.pawradise.vetcare.event.VaccinationEventPublisher;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import com.pawradise.vetcare.repositories.VaccinationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class VaccinationService {

    private final VaccinationRepository vaccinationRepo;
    private final MedicalRecordRepository recordRepo;
    private final VaccinationEventPublisher publisher;

    @Transactional
    public VaccinationResponse add(VaccinationRequest r) {
        requireValidDates(r);
        String vaccineName = r.vaccineName().trim();
        MedicalRecord record = recordRepo.findByAnimalId(r.animalId())
                .orElseThrow(() -> new ResourceNotFoundException("No medical record for animal " + r.animalId()));

        if (vaccinationRepo.existsByMedicalRecordAnimalIdAndVaccineNameIgnoreCaseAndAdministeredAt(
                r.animalId(), vaccineName, r.administeredAt())) {
            throw new ConflictException("Vaccination '" + vaccineName
                    + "' already recorded for animal " + r.animalId() + " on " + r.administeredAt());
        }

        Vaccination v = new Vaccination();
        v.setMedicalRecord(record);
        v.setVaccineName(vaccineName);
        v.setVaccineType(r.vaccineType());
        v.setBatchNumber(r.batchNumber());
        v.setAdministeredAt(r.administeredAt());
        v.setNextDueDate(r.nextDueDate());
        Vaccination saved = vaccinationRepo.save(v);
        publisher.publishAdded(saved);
        return VaccinationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public VaccinationStatusResponse status(Long animalId) {
        recordRepo.findByAnimalId(animalId)
                .orElseThrow(() -> new ResourceNotFoundException("No medical record for animal " + animalId));

        List<Vaccination> all = vaccinationRepo.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(animalId);

        // latest shot of each vaccine decides whether it is overdue
        Map<String, Vaccination> latest = new LinkedHashMap<>();
        for (Vaccination v : all) latest.putIfAbsent(v.getVaccineName().toLowerCase(Locale.ROOT), v);

        LocalDate today = LocalDate.now();
        List<String> overdue = latest.values().stream()
                .filter(v -> v.getNextDueDate() != null && v.getNextDueDate().isBefore(today))
                .map(Vaccination::getVaccineName)
                .toList();

        boolean upToDate = !all.isEmpty() && overdue.isEmpty();
        return new VaccinationStatusResponse(animalId, upToDate, overdue,
                all.stream().map(VaccinationResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public List<VaccinationResponse> list(Long animalId) {
        List<Vaccination> found = animalId == null
                ? vaccinationRepo.findAll()
                : vaccinationRepo.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(animalId);
        return found.stream().map(VaccinationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VaccinationResponse get(Long id) {
        return VaccinationResponse.from(find(id));
    }

    /** Corrects a vaccination. It cannot be moved to another animal. */
    @Transactional
    public VaccinationResponse update(Long id, VaccinationRequest r) {
        Vaccination v = find(id);
        Long animalId = v.getMedicalRecord().getAnimalId();
        if (!animalId.equals(r.animalId())) {
            throw new ConflictException("Vaccination " + id + " belongs to animal " + animalId);
        }
        requireValidDates(r);
        String name = r.vaccineName().trim();
        boolean duplicate = vaccinationRepo.findByMedicalRecordAnimalIdOrderByAdministeredAtDesc(animalId)
                .stream()
                .anyMatch(o -> !o.getId().equals(id)
                        && o.getVaccineName().equalsIgnoreCase(name)
                        && o.getAdministeredAt().equals(r.administeredAt()));
        if (duplicate) {
            throw new ConflictException("Vaccination '" + name + "' already recorded on " + r.administeredAt());
        }
        v.setVaccineName(name);
        v.setVaccineType(r.vaccineType());
        v.setBatchNumber(r.batchNumber());
        v.setAdministeredAt(r.administeredAt());
        v.setNextDueDate(r.nextDueDate());
        return VaccinationResponse.from(vaccinationRepo.save(v));
    }

    @Transactional
    public void delete(Long id) {
        vaccinationRepo.delete(find(id));
    }

    private Vaccination find(Long id) {
        return vaccinationRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vaccination " + id + " not found"));
    }

    private void requireValidDates(VaccinationRequest r) {
        if (r.administeredAt().isAfter(LocalDate.now())) {
            throw new ConflictException("Administration date cannot be in the future");
        }
        if (r.nextDueDate() != null && !r.nextDueDate().isAfter(r.administeredAt())) {
            throw new ConflictException("Next due date must be after administration date");
        }
    }
}
