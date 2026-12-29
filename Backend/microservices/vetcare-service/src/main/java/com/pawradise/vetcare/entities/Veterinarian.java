package com.pawradise.vetcare.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
public class Veterinarian implements Identified {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank private String firstName;
    @NotBlank private String lastName;
    @NotBlank @Column(unique = true) private String licenseNumber;
    private String phone;
    @Email private String email;
    private Long userId;
    @Enumerated(EnumType.STRING) private VeterinarianStatus status = VeterinarianStatus.ACTIVE;
    @NotNull @ManyToOne(optional = false) private VeterinaryClinic clinic;
}
