package com.pawradise.vetcare.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity @Getter @Setter @NoArgsConstructor
public class Consultation implements Identified {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Column(length = 1000) private String diagnosis;
    @NotNull @Enumerated(EnumType.STRING) private Severity severity;
    @Positive private Double weightKg;
    @OneToOne(optional = false) private Appointment appointment;
    @ManyToOne(optional = false) @OnDelete(action = OnDeleteAction.CASCADE) private MedicalRecord medicalRecord;
}
