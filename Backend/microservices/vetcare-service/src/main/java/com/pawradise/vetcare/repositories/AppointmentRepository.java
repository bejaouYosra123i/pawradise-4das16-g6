package com.pawradise.vetcare.repositories;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByAnimalId(Long animalId);

    List<Appointment> findByVeterinarianId(Long veterinarianId);

    boolean existsByAnimalIdAndDateTimeBetweenAndStatusNot(
            Long animalId, LocalDateTime from, LocalDateTime to, AppointmentStatus status);

    boolean existsByRescueMissionIdAndStatusNot(Long rescueMissionId, AppointmentStatus status);
}
