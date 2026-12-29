package com.pawradise.lostandfoundservice.entity;

import com.pawradise.lostandfoundservice.enums.MedicalCheck;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@DiscriminatorValue("LOST")
@Getter
@Setter
@NoArgsConstructor
public class LostReport extends Report {

    private String petName;
    private LocalDate lostDate;

    private Boolean medicalPriority;

    @Enumerated(EnumType.STRING)
    private MedicalCheck medicalCheck;

    @Column(length = 1000)
    private String medicalAlert;

    private Integer criticalWindowHours;
    private LocalDateTime medicalDeadline;

    private LocalDateTime lastHotzoneAlertAt;
}