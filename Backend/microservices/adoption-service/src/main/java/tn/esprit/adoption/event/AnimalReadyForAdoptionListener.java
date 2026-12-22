package tn.esprit.adoption.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.adoption.config.RabbitMQConfig;
import tn.esprit.adoption.entity.AnnonceAdoption;
import tn.esprit.adoption.repository.AnnonceAdoptionRepository;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnimalReadyForAdoptionListener {

    private final AnnonceAdoptionRepository repository;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_ANIMAL_READY)
    @Transactional
    public void onAnimalReady(AnimalReadyForAdoptionEvent event) {
        log.info("AnimalReadyForAdoption reçu : mission {} / animal {}",
                event.missionCode(), event.animalId());

        if (event.animalId() == null) {
            log.warn("Message ignoré : animalId absent");
            return;
        }

        String idAnimal = String.valueOf(event.animalId());

        // Idempotence : un message reçu deux fois ne crée pas de doublon
        if (repository.existsByIdAnimalAndDisponibleTrue(idAnimal)) {
            log.info("Annonce déjà disponible pour l'animal {} : aucune création", idAnimal);
            return;
        }

        String refuge = (event.refugeZone() == null || event.refugeZone().isBlank())
                ? "ANIMAL-RESCUE" : event.refugeZone();

        AnnonceAdoption annonce = new AnnonceAdoption();
        annonce.setIdAnimal(idAnimal);
        annonce.setIdRefuge(refuge);
        annonce.setDescription(String.format(
                "%s secouru (mission %s), état : %s. Prêt à l'adoption depuis %s.",
                event.animalType(), event.missionCode(),
                event.animalCondition(), event.readySince()));
        annonce.setDateAnnonce(LocalDate.now());
        annonce.setDisponible(true);

        AnnonceAdoption saved = repository.save(annonce);
        log.info("Annonce {} créée automatiquement pour l'animal {}", saved.getId(), idAnimal);
    }
}