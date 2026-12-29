# Contrat API PAWRADISE

Contrat dérivé des contrôleurs présents dans `Backend/microservices` (routes proxifiées par le gateway). Base en développement : `http://localhost:8888`; le navigateur appelle `/api/*`, Vite retire `/api` avant transmission. Aucune configuration Spring Security/JWT n’a été trouvée : les appels sont sans authentification. Les contrôleurs Spring renvoient leurs DTO/entités directement; erreurs HTTP selon Spring MVC, et `FallbackController` renvoie 503 `{service,message}` ou `{status,message}`. Pas de configuration CORS du gateway nécessaire pour le proxy Vite.

## Gateway

| Service | Préfixe public | Cible Eureka | Filtre |
|---|---|---|---|
| Lost & Found | `/lost-found/**` | `lost-and-found-service` | StripPrefix=1 |
| Adoption | `/adoption/**` | `adoption-service` | StripPrefix=1 |
| Sauvetage | `/rescue/**` | `animal-rescue-service` | StripPrefix=1, circuit breaker `/fallback/ms` |
| VetCare | `/vetcare/**` | `vetcare-service` | StripPrefix=1 |
| Boutique | `/marketplace/**` | `marketplace` | StripPrefix=1, circuit breaker `/fallback/marketplace` |
| Dons | `/donation/**` | `donation-service` | StripPrefix=1 |

## Lost and Found

Base `/lost-found`; contrôleurs sous `/api`.

| Méthode | Chemin | Entrée / sortie |
|---|---|---|
| GET | `/api/reports` | liste de rapports |
| GET | `/api/reports/search`, `/nearby` | paramètres de recherche/géolocalisation du contrôleur |
| GET | `/api/reports/{id}` | rapport |
| PUT | `/api/reports/{id}/status`, `/handover` | mise à jour de statut / transfert |
| GET | `/api/lost-reports`, `/api/lost-reports/{id}`, `/urgent` | liste/détail/urgents |
| POST, PUT, DELETE | `/api/lost-reports[/{id}]` | CRUD, corps `LostReport` validé |
| POST, GET, PUT, DELETE | `/api/found-reports[/{id}]` | CRUD, corps `FoundReport` validé |
| POST | `/api/found-reports/{id}/transfer-to-adoption`, `/rescue` | action |
| POST/GET | `/api/reports/{id}/sightings`, `/api/sightings/{id}` | création/liste/détail de signalements |
| POST/GET | `/api/reports/{id}/claims`, `/api/claims/{id}` | demandes de propriété |
| POST/GET | `/api/sightings/{id}/evidences`, `/api/claims/{id}/evidences` | preuves |
| GET/PUT/DELETE | `/api/matches/{reportId}`, `/api/matches/{id}/confirm`, `/reject`, `/{id}` | rapprochement |

Les DTO principaux sont déclarés dans `lostandfoundservice` entities/dto; listes variables selon les contrôleurs, aucune pagination uniforme n’est garantie. Pas de MultipartFile trouvé; image/photo éventuelle doit être une propriété JSON. Auth non requise. Gap: le `/api/reports` n’expose pas de create/delete générique; les créations sont séparées perdu/trouvé. Les filtres sont spécifiques aux méthodes search/nearby.

## Sauvetage animalier

Base `/rescue`; DTO `RescueRequestCreateDTO`/`RescueRequestResponseDTO`, `RescueMissionCreateDTO`/`RescueMissionResponseDTO`; statuts `RequestStatus`.

| Méthode | Chemin | Entrée / sortie |
|---|---|---|
| GET/POST | `/api/rescue/requests` | filtre optionnel `status`; création `@Valid RescueRequestCreateDTO`, 201 |
| GET/PUT/DELETE | `/api/rescue/requests/{id}` | détail/mise à jour DTO/suppression 204 |
| GET/POST | `/api/rescue/missions` | liste/création DTO |
| GET/PUT/DELETE | `/api/rescue/missions/{id}` | détail/mise à jour/suppression |
| POST | `/api/rescue/missions/{id}/assign-team/{teamId}`, `/smart-assign`, `/dispatch`, `/request-resources`, `/procure-resources`, `/sync-resources`, `/start`, `/complete` | actions mission |
| GET/POST/PUT/DELETE | `/api/rescue/teams`, `/api/rescue/resources` | CRUD auxiliaire |

DTOs et enums dans `animal_rescue_service.dto`/`enums`. Les routes CRUD de ressources sont `/api/rescue/resources`. Pas de multipart ni de pagination constatés. La sécurité réelle du service applique ces rôles Keycloak :

| Accès | Rôle |
|---|---|
| GET `/api/rescue/missions[/**]` | Public |
| POST `/api/rescue/requests` | `USER`, `RESCUE_SERVICE` ou `ADMIN` |
| GET/PUT/DELETE des demandes et autres opérations `/api/rescue/**` | `RESCUE_SERVICE` ou `ADMIN` |
| Actuator protégé | `ADMIN` |

Le frontend Animal Rescue est servi à `/sauvetage`. Il propose l’envoi de demandes pour `USER`, puis les listes et opérations de gestion pour `RESCUE_SERVICE`/`ADMIN`; les missions restent consultables publiquement. Les actions de mission comprennent affectation manuelle/automatique, dispatch avec ressources, demande/approvisionnement/synchronisation de ressources, démarrage et clôture avec résultat.

## Adoption

Base `/adoption`; annonce `AnnonceAdoption`, candidature `Candidature`; `@Valid` sur créations annonce/candidature et mise à jour annonce. Champs: annonce `{id,idAnimal,idRefuge,description,dateAnnonce,disponible}`; `idAnimal`/`idRefuge` `@NotBlank`, description nullable max colonne 2000, date `LocalDate`, disponible booléen vrai par défaut. Le JSON ignore `candidatures`. Candidature `{id,idCandidat,message,dateDepot,statut}`; `idCandidat` `@NotBlank`, message nullable max 2000, date fixée par service, statut initial imposé `EN_ATTENTE`. Enum `EN_ATTENTE | EN_EXAMEN | APPROUVEE | REFUSEE | ANNULEE`. Les relations sont `@JsonIgnore`.

| Méthode | Chemin | Entrée / sortie |
|---|---|---|
| GET | `/api/annonces?disponible=` | liste d’annonces |
| GET | `/api/annonces/{id}`, `/{id}/details` | annonce / `AnnonceDetailsDto` |
| POST/PUT/DELETE | `/api/annonces[/{id}]` | JSON annonce; création 201; suppression 204 |
| PATCH | `/api/annonces/{id}/publier`, `/{id}/cloturer` | transition d’annonce |
| POST | `/api/annonces/{annonceId}/candidatures` | candidature |
| GET | `/api/candidatures`, `/api/annonces/{annonceId}/candidatures`, `/api/candidatures/{id}` | candidatures |
| PUT/PATCH/DELETE | `/api/candidatures/{id}`, `/{id}/statut`, `/{id}` | modification/statut/suppression |

Le détail annonce ajoute `nombreCandidatures` (long), `rapportLostAndFound` (ReportDto nullable) et `origine`. Transition acceptée: `EN_ATTENTE → EN_EXAMEN|ANNULEE`, `EN_EXAMEN → APPROUVEE|REFUSEE|ANNULEE`; le reste répond conflit 409. L’approbation ferme l’annonce et peut fermer le rapport Lost & Found et refuser les autres candidatures actives. Pas de fichiers ni pagination. Auth absente. Comme le gateway était inaccessible lors de Phase 2, les échantillons réels sont bloqués; formes définies dans [`VERIFICATION.md`](VERIFICATION.md).

## VetCare

Base `/vetcare`; DTOs Java des contrôleurs VetCare.

| Méthode | Chemin | Entrée / sortie |
|---|---|---|
| POST/GET/PUT/DELETE | `/api/vetcare/medical-records[/{id}]` | dossier médical; GET liste/détail |
| GET | `/api/vetcare/animals/{animalId}/medical-record`, `/vaccination-status` | suivi animal |
| POST | `/api/vetcare/vaccinations`, `/api/vetcare/treatment-estimates` | vaccination/devis |
| GET/POST | `/api/vetcare/appointments[/{id}]` | liste/détail/création depuis sauvetage |
| PATCH | `/api/vetcare/appointments/{id}/reschedule`, `/cancel`, `/complete` | actions rendez-vous |
| POST | `/api/vetcare/appointments/from-rescue-request`, `/from-rescue-mission/{missionId}` | suivi après sauvetage |
| GET | `/api/vetcare/adoption-clearance/{annonceId}` | autorisation adoption |
| POST | `/api/vetcare/vaccine-reminders/run` | déclenchement rappels |

Pas de MultipartFile/pagination/auth constatés. Gap: endpoint de rendez-vous public disponible seulement via création liée à sauvetage; pas de catalogue de cliniques établi.

## Marketplace

Base `/marketplace`; ressources Java controller/entity/DTO, prix exposés dans les DTO de produit (devise à confirmer dans les données).

| Méthode | Chemin | Entrée / sortie |
|---|---|---|
| GET/POST/PUT/DELETE | `/api/products[/{id}]` | catalogue CRUD; `GET /recommendations/{animalId}` |
| GET/POST/PUT/DELETE | `/api/categories[/{id}]` | catégories |
| GET/POST/PUT/DELETE | `/api/sellers[/{id}]` | vendeurs; activation/suspension, notifications |
| GET/POST/DELETE | `/api/cart/{userId}`, `/{userId}/items`, `/{userId}/items/{itemId}` | panier |
| POST | `/api/cart/{userId}/checkout` | commande |
| POST/GET | `/api/orders`, `/api/orders/{id}`, `/user/{userId}`, `/seller/{sellerId}`, `/campaign/{campaignId}` | commandes; POST adoption-kit/campaign/rescue-supplies |
| PUT | `/api/orders/{id}/cancel` | annulation |
| POST/GET | `/api/payments/orders/{orderId}/pay`, `/api/payments/orders/{orderId}` | paiement |
| GET/PUT | `/api/deliveries/tracking/{trackingNumber}`, `/orders/{orderId}`, `/orders/{orderId}/status` | livraison |
| GET | `/api/coupons`, `/api/coupons/user/{userId}` | coupons |

Pas de multipart/pagination/auth observés. Gap: panier/checkout nécessitent `userId` non issu d’un système d’identité; aucun paiement ne doit être simulé.

## Dons et ressources (Node/Express)

Base `/donation`; MongoDB requis. `routes/index.js` monte CRUD générique (GET/POST/GET id/PUT/DELETE) sur les ressources ci-dessous. Les schémas Mongoose déterminent leurs champs.

| Préfixe | Ressource |
|---|---|
| `/api/donations/campaigns` | campagnes; GET rapport `/:id/report`, POST spend/refund |
| `/api/donations/donors` | donateurs |
| `/api/donations/sponsorships` | parrainages; POST spécifique |
| `/api/donations/receipts` | reçus |
| `/api/donations` | dons |
| `/api/resources/categories`, `/inventory`, `/requests`, `/allocations`, `/distributions`, `/` | ressources |

Pas de pagination/file upload/auth visible; validation selon Mongoose et le middleware `errorHandler`. Gaps: aucun endpoint dédié au paiement du don identifié; schémas et statuts doivent être confirmés dans `models/` avant formulaire complet.

## Limites transverses

Le profil local est uniquement un carnet de coordonnées (localStorage), sans identité ou autorisation; activité interservices impossible sans identifiant utilisateur commun. Les compteurs de la page d’accueil affichent `–` si la liste ne répond pas. La découverte des contrôleurs ne remplace pas des tests de contrat sur les services démarrés.
