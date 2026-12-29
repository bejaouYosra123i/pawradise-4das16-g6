package com.pawradise.animal_rescue_service.repository;

import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RescueMissionRepository extends JpaRepository<RescueMission, Long> {

    List<RescueMission> findByStatus(MissionStatus status);

    Optional<RescueMission> findByRequestId(Long requestId);

    boolean existsByRequestId(Long requestId);

    boolean existsByTeamId(Long teamId);

    boolean existsByMissionCodeIgnoreCase(String missionCode);

    boolean existsByMissionCodeIgnoreCaseAndIdNot(String missionCode, Long id);
}
