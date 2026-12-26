package com.pawradise.vetcare.repositories;

import com.pawradise.vetcare.entities.Veterinarian;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VeterinarianRepository extends JpaRepository<Veterinarian, Long> {}
