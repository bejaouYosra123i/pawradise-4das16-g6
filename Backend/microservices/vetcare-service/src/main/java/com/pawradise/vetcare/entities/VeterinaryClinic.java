package com.pawradise.vetcare.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
public class VeterinaryClinic implements Identified {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank private String name;
    private String description;
    private String address;
    private String city;
    private String phone;
    @Email private String email;
    private String openingHours;
    private Boolean emergencyService = false;
}
