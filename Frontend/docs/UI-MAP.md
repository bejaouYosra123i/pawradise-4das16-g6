# Carte des fonctionnalités et écrans

Les groupes sont tracés contre les contrôleurs actuels. Les écrans sont livrés dans l’ordre demandé; les groupes non encore construits restent explicitement marqués « à faire ».

## Lost & Found — plan avant implémentation

| Fonctionnalité / groupe controller | Endpoints | Écran / composant choisi |
|---|---|---|
| Rapports communs (`ReportController`) | GET `/api/reports`, `/search`, `/nearby`, `/{id}`, PUT `/{id}/status`, `/{id}/handover` | `LostFoundPage`: filtres Tous/Perdus/Trouvés/Urgents, recherche, proximité géolocalisée, grille; drawer de détail avec état, remise et localisation |
| Signalements perdus (`LostReportController`) | GET/POST `/api/lost-reports`, GET/PUT/DELETE `/{id}`, POST `/{id}/medical-check`, GET `/urgent` | Formulaire perdu, détail enrichi, contrôle médical, actions de statut; collection urgente fusionnée dans l’onglet Urgents |
| Signalements trouvés (`FoundReportController`) | GET/POST `/api/found-reports`, GET/PUT/DELETE `/{id}`, POST `/{id}/transfer-to-adoption`, `/{id}/rescue` | Formulaire trouvé; détail et actions transfert adoption / sauvetage (si blessé et pas déjà transmis) |
| Observations (`SightingController`) | GET/POST `/api/reports/{reportId}/sightings`, GET/PUT/DELETE `/api/sightings/{id}` | Onglet Observations du détail; ajout/modification/suppression avec confirmation |
| Revendications (`OwnershipClaimController`) | GET/POST `/api/reports/{reportId}/claims`, GET/PUT/DELETE `/api/claims/{id}`, POST `/api/claims/{id}/verify`, PUT `/{id}/accept`, `/{id}/reject` | Onglet Revendications; formulaire, vérification et transitions sur états en attente |
| Preuves (`EvidenceController`) | GET/POST `/api/sightings/{id}/evidences`, `/api/claims/{id}/evidences`, GET/PUT/DELETE `/api/evidences/{id}` | Sous-section Preuves dans observation/revendication; URL et type, édition/suppression |
| Rapprochements (`AnimalMatchController`) | GET `/api/matches/{reportId}`, PUT `/{id}/confirm`, `/{id}/reject`, DELETE `/{id}` | Onglet Rapprochements; statut et actions confirm/rejeter/supprimer |

Enums source: CaseStatus `OPEN, MATCHED, CLAIMED, RECOVERED, CLOSED`; ClaimStatus `PENDING, ACCEPTED, REJECTED`; MatchStatus `SUGGESTED, CONFIRMED, REJECTED`; MedicalCheck `NOT_IDENTIFIED, NO_RECORD, NO_CONDITION, PRIORITY, VETCARE_UNAVAILABLE`. Aucun `@Valid`/contrainte Bean Validation n’est posé sur ces entités de signalement; validations du formulaire: coordonnées textuelles non vides selon l’usage, dates et URL au format HTML, coordonnées numériques optionnelles. Les champs restent facultatifs quand l’API les accepte facultatifs.

## Autres modules

| Module | Statut |
|---|---|
| Sauvetage animalier | Écrans demandes, missions, équipes et besoins en ressources livrés dans `src/features/animal-rescue/AnimalRescuePage.tsx` |
| VetCare | À cartographier avant implémentation |
| Boutique | À cartographier avant implémentation |
| Dons & ressources | À cartographier avant implémentation |
| Adoption | Écrans existants: catalogue, annonce, candidature et clearance; couverture des groupes à compléter dans l’étape de polish |

### Sauvetage animalier

| Fonctionnalité / contrôleur | Endpoints | Écran / actions |
|---|---|---|
| Demandes (`RescueRequestController`) | GET/POST `/api/rescue/requests`, GET/PUT/DELETE `/{id}` | Onglet Demandes, filtre par statut, formulaire public de signalement et édition/suppression réservées à l’équipe |
| Missions (`RescueMissionController`) | GET/POST `/api/rescue/missions`, GET/PUT/DELETE `/{id}` | Missions visibles publiquement; création à partir d’une demande en attente; édition et suppression par l’équipe |
| Affectation et cycle de vie | `/{id}/assign-team/{teamId}`, `/{id}/smart-assign`, `/dispatch`, `/start`, `/complete` | Affectation manuelle/automatique, déploiement, démarrage et clôture avec résultat |
| Ressources (`ResourceRequirementController`) | GET/POST/PUT/DELETE `/api/rescue/resources` | Onglet Ressources et rattachement d’un besoin à une mission |
| Équipes (`RescueTeamController`) | GET/POST/PUT/DELETE `/api/rescue/teams` | Onglet Équipes, CRUD et visibilité du type/disponibilité |
| Logistique interservices | `/{id}/request-resources`, `/procure-resources`, `/sync-resources` | Demande auprès de Donation, approvisionnement hybride Marketplace/Donation et synchronisation |

Les contrôles UI suivent les règles de `SecurityConfig`: consultation des missions publique, création d’une demande avec `USER`, `RESCUE_SERVICE` ou `ADMIN`, et gestion réservée à `RESCUE_SERVICE`/`ADMIN`. Les contrôles côté interface ne remplacent pas l’autorisation appliquée par le backend.
