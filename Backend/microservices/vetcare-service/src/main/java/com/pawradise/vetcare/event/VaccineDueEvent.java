package com.pawradise.vetcare.event;

import java.time.LocalDate;
import java.util.List;

public record VaccineDueEvent(Long animalId, List<String> overdueVaccines, LocalDate checkedOn) {}
