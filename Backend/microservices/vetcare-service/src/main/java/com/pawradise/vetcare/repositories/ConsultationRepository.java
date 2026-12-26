package com.pawradise.vetcare.repositories;

import com.pawradise.vetcare.entities.Consultation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {
    boolean existsByAppointmentId(Long id);
    java.util.List<Consultation> findByMedicalRecordAnimalId(Long animalId);
}
