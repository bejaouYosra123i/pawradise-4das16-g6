package com.pawradise.animal_rescue_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "processed_async_events")
@Getter
@Setter
@NoArgsConstructor
public class ProcessedAsyncEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String eventKey;

    @Column(nullable = false)
    private String eventType;

    private LocalDateTime processedAt;

    public ProcessedAsyncEvent(String eventKey, String eventType) {
        this.eventKey = eventKey;
        this.eventType = eventType;
        this.processedAt = LocalDateTime.now();
    }
}
