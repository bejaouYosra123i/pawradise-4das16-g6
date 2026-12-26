package com.pawradise.vetcare.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
public class VeterinarianSpeciality implements Identified {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    private String description;
    @NotNull @ManyToOne(optional = false) private Veterinarian veterinarian;
    @NotNull @ManyToOne(optional = false) private Specialty specialty;
}
