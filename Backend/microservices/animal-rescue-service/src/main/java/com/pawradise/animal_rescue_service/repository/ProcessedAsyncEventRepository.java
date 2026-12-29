package com.pawradise.animal_rescue_service.repository;

import com.pawradise.animal_rescue_service.entity.ProcessedAsyncEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedAsyncEventRepository extends JpaRepository<ProcessedAsyncEvent, Long> {

    boolean existsByEventKey(String eventKey);
}
