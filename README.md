# 🐾 Pawradise

> Une plateforme unique pour la **protection, le sauvetage, l'adoption, la santé et le bien-être des animaux**.
> Elle met en relation citoyens, refuges, bénévoles, vétérinaires et donateurs.

Projet réalisé en architecture **microservices** par le groupe **4DAS16 – G6**, sous la supervision de **Ghassen Hamouda**.

---

## 📌 Problématique

> Comment coordonner citoyens, sauveteurs, vétérinaires et associations pour sauver, soigner et placer plus vite les animaux en détresse ?

Aujourd'hui, les acteurs de la protection animale travaillent chacun de leur côté :

- **Acteurs dispersés** : citoyens, sauveteurs, vétérinaires et refuges ne sont pas connectés.
- **Information perdue** : un animal trouvé blessé n'est pas toujours signalé à une équipe de sauvetage.
- **Réaction trop lente** : un animal blessé attend une intervention.

Pawradise réunit tous ces acteurs dans un même écosystème numérique.

---

## ✨ Fonctionnalités principales

| Microservice | Fonctionnalités |
|---|---|
| **Lost & Found Animals** | Signalements perdus / trouvés, recherche par proximité, observations, rapprochements, réclamations de propriété |
| **Animal Rescue** | Demandes classées par urgence, missions, équipes et bénévoles, suivi et rapport de mission |
| **Adoption** | Annonces et candidatures, évaluation des adoptants, rencontres, contrats et suivi post-adoption |
| **Pet Marketplace & E-commerce** | Catalogue et panier, commandes et paiement (simulé), livraison et retours |
| **VetCare** | Cliniques et rendez-vous, dossiers médicaux, vaccins et traitements |
| **Donation & Resource Management** | Campagnes et dons, parrainages, stock de ressources, attribution aux refuges |

---

## 🏗️ Architecture finale (Validation 2)

Les clients passent **uniquement** par l'**API Gateway** (`:8888`), qui assure le routage dynamique `lb://` via **Eureka** (double instance `:8761` / `:8762`), la résilience (**Resilience4j** Circuit Breaker) et la validation des jetons JWT **Keycloak** (`:8180`, realm `pawradise`).
Les services communiquent de manière synchrone (via Eureka avec répartition de charge et propagation JWT) et asynchrone via **RabbitMQ** (`pawradise.events`).

### Ports et bases de données réels

| Composant | Port(s) | Base de données / Technologie |
|---|---|---|
| **Frontend React (Vite dev / Nginx Docker)** | `5173` / `3000` | React 18, TypeScript, Vite, Keycloak PKCE S256 |
| **API Gateway** | `8888` | Spring Cloud Gateway (WebFlux), JWT, Resilience4j, Swagger unifié |
| **Eureka Server 1 / 2** | `8761` / `8762` | Spring Cloud Netflix Eureka (réplication pair à pair) |
| **Keycloak** | `8180` | OpenID Connect / OAuth2 (realm `pawradise`) |
| **RabbitMQ** | `5672` (UI `15672`) | Exchange `pawradise.events` |
| **MS1 Lost & Found** | `8081` | Spring Boot · PostgreSQL `lostfound_db` (`5440`) |
| **MS2 Animal Rescue** | `8082` | Spring Boot · PostgreSQL `animalrescue_db` (`5431`) |
| **MS3 VetCare** | `8083` | Spring Boot · PostgreSQL `vetcare_db` (`5439`) |
| **MS4 Pet Marketplace** | `8084` (+ `8094` `instance2`) | Spring Boot · PostgreSQL `marketplace_db` (`5432`) |
| **MS5 Adoption** | `8085` | Spring Boot · PostgreSQL `adoption_db` (`5438`) |
| **MS6 Donation & Resource (partagé)** | `8086` | Node.js · MongoDB `donation_db` (`27017`) |
| **Prometheus / Grafana (observabilité)** | `9090` / `3001` | Stack optionnelle `monitoring/docker-compose.monitoring.yml` |

> Les diagrammes finaux et séquences des scénarios démontrés se trouvent dans [`Documentation/Diagrams/ARCHITECTURE_ET_SEQUENCES_V2.md`](./Documentation/Diagrams/ARCHITECTURE_ET_SEQUENCES_V2.md) (en complément des diagrammes de conception Validation 1 dans [`Documentation/Diagrams`](./Documentation/Diagrams)).

### Écarts par rapport à la conception de Validation 1 (et justification)

| Élément | Validation 1 | Validation 2 (implémenté) | Justification |
|---|---|---|---|
| **Port API Gateway** | `:8080` | `:8888` | Évite les conflits avec Keycloak et aligne le proxy Frontend (`vite.config.ts`, `nginx.conf`). |
| **Ports Adoption / VetCare** | `:8083` / `:8085` | VetCare `:8083` · Adoption `:8085` | Harmonisation avec les configurations effectives des modules et Compose. |
| **Config Server** | Prévu sur `:8888` | Non déployé | Configuration externalisée via `application.properties`, profils et variables d'environnement Docker. |
| **Haute disponibilité Eureka** | 1 instance (`:8761`) | **2 instances** (`:8761` & `:8762`) | Réplication pair à pair et tolérance aux pannes. |
| **Base Donation & Resource** | PostgreSQL | **MongoDB** (`27017`, Node.js) | Service partagé polyglotte adapté aux documents de dons/campagnes. |
| **Client HTTP synchrone (Marketplace)** | OpenFeign | **`RestClient @LoadBalanced`** (via Eureka) | API Spring Boot native avec intercepteur de propagation JWT et gestion d'indisponibilité (`503`). |
| **Erreurs API (Marketplace)** | Format JSON simple | **RFC 9457 `ProblemDetail`** (+ `message`/`timestamp`) | Standard HTTP lisible avec rétrocompatibilité Frontend. |
| **Frontend** | Angular / React + Flutter | **React 18 (Vite)** | Consolidation sur une SPA unique consommant uniquement `/api/**` via la Gateway. |
| **Valeur ajoutée** | Non prévue | **Prometheus + Grafana + CI GitHub Actions** | Métriques `/actuator/prometheus`, dashboard pré-provisionné et tests automatisés. |

### Comptes et rôles de test Keycloak (realm `pawradise`)

- **Client public Frontend** : `pawradise-frontend` (Standard Flow + PKCE `S256`, `redirectUris`: `http://localhost:5173/*`, `http://localhost:3000/*`).
- **Rôles realm déclarés** (`Documentation/realm-pawradise.json` et `realm-pawradise.json`) : `USER`, `BUYER`, `SELLER`, `ADMIN`, `ADOPTION_SERVICE`, `RESCUE_SERVICE`, `DONATION_ADMIN`, `DONATION_SERVICE`, `LOSTFOUND_SERVICE`.
- **Comptes de démonstration inclus dans l'export** (environnement local uniquement) :

| Utilisateur | Mot de passe | Rôles |
|---|---|---|
| `adminuser` | `admin` | `ADMIN`, `USER` |
| `testuser` | `test` | `USER` |
| `buyer1` | `buyer` | `USER`, `BUYER` |
| `seller1` | `seller` | `USER`, `BUYER`, `SELLER` |
| `rescueuser` | `rescue` | `RESCUE_SERVICE`, `USER` |

- **Client confidentiel `marketplace-admin-client`** : `serviceAccountsEnabled: true`, rôles `realm-management` (`view-realm`, `view-users`, `manage-users`), secret fourni uniquement via la variable d'environnement `KEYCLOAK_ADMIN_CLIENT_SECRET` (jamais dans Git — voir [`Frontend/README.md`](./Frontend/README.md)).

### Démarrage rapide

**1. Docker Compose (stack complète)** — copier `Backend/microservices/.env.example` en `Backend/microservices/.env` puis renseigner les valeurs locales :

```powershell
cd Backend\microservices
docker compose config --quiet
docker compose up -d
docker compose ps
```

**2. Monitoring optionnel (Prometheus + Grafana)** — depuis la racine du dépôt :

```powershell
docker compose -f monitoring/docker-compose.monitoring.yml up -d
```

- Prometheus : `http://localhost:9090/targets`
- Grafana : `http://localhost:3001/d/pawradise-marketplace/pawradise-marketplace-monitoring` (`admin` / `admin`)

**3. Frontend local (développement)** :

```powershell
cd Frontend
npm install
npm run dev
```

- Interface : `http://localhost:5173` (proxy `/api` → `http://localhost:8888`)
- Swagger UI unifié via la Gateway : `http://localhost:8888/swagger-ui.html` (définition **Marketplace** : `/marketplace/v3/api-docs`)
- Collection Postman : [`Documentation/Pawradise_Marketplace.postman_collection.json`](./Documentation/Pawradise_Marketplace.postman_collection.json)
- Collection Postman VetCare : [`Documentation/Pawradise_VetCare.postman_collection.json`](./Documentation/Pawradise_VetCare.postman_collection.json)
- Export realm Keycloak : [`Documentation/realm-pawradise.json`](./Documentation/realm-pawradise.json)

## 📸 Eureka Dashboard

Le serveur Eureka permet la découverte et l'enregistrement
des différents microservices de la plateforme Pawradise.

Tous les microservices sont enregistrés et affichent
un statut UP.

![Eureka Dashboard](Documentation/eureka-dashboard.png)

### Principes de conception

- **Un service = un domaine métier** (règles, modèle de données et API REST propres).
- **Une base de données par service** : aucun accès direct à la base d'un autre service.
- **Références par identifiants stables** (`animalId`, `userId`, `clinicId`, `shelterId`) plutôt que par copie de données.
- **REST** pour les échanges synchrones, **RabbitMQ** pour les événements asynchrones.
- **Démarrer simple** : REST, bases PostgreSQL séparées, Docker Compose et quelques événements, puis enrichir.

### Échanges entre les services

**Synchrone (REST / OpenFeign)**

| # | Source → Cible | Objet |
|---|---|---|
| 1 | Animal Rescue → Donation & Resources | Demander nourriture, médicaments, équipements |
| 2 | Animal Rescue → Adoption | Transmettre un animal prêt à être adopté |
| 3 | Lost & Found → Adoption | Orienter un animal retrouvé vers l'adoption |
| 4 | Adoption → VetCare | Consulter le dossier médical et les vaccins |
| 5 | Adoption → Marketplace | Proposer un kit de bienvenue |
| 6 | Donation & Resources → Marketplace | Acheter les fournitures manquantes au stock |

**Asynchrone (RabbitMQ)**

| Événement | Émis par | Consommé par / effet |
|---|---|---|
| `RescueReferralRequested` | Lost & Found | Animal Rescue : crée une demande de sauvetage |
| `RescueMissionCompleted` | Animal Rescue | VetCare : soins vétérinaires, animal prêt à l'adoption |
| `ResourceAllocated` | Donation & Resources | Animal Rescue : fournitures confirmées pour l'opération |
| `AdoptionCompleted` | Adoption | Lost & Found, Animal Rescue, VetCare, Donation & Resources (clôture des dossiers, rattachement du dossier médical, fin du parrainage) |
| `OrderDelivered` *(proposé)* | Marketplace | Donation & Resources : mise à jour du stock |

> ⚠️ Les événements marqués « proposé » sont à valider avec l'équipe.

---

## 🛠️ Technologies

| Catégorie | Technologies |
|---|---|
| **Backend** | Spring Boot, Spring Cloud Gateway, OpenAPI / Swagger |
| **Base de données** | PostgreSQL (PostGIS pour la recherche par proximité) |
| **Communication** | API REST (OpenFeign), RabbitMQ |
| **Infrastructure** | Docker / Docker Compose, Eureka (annuaire), Config Server |
| **Sécurité** | Keycloak (OAuth2), JWT |
| **Frontend** | Angular / React (web), Flutter (mobile) |

---

## 📁 Structure du dépôt

```
pawradise-4das16-g6/
├── Backend/
│   ├── lost-found-service/
│   ├── animal-rescue-service/
│   ├── adoption-service/
│   ├── marketplace-service/
│   ├── vetcare-service/
│   └── donation-resource-service/
├── Frontend/
├── Documentation/
│   ├── Presentation/
│   ├── Diagrams/
│   └── Dossier technique
└── README.md
```

---

## 👥 Équipe et répartition

| Membre | Service individuel | Part du service collectif (Donation & Resource) |
|---|---|---|
| **Hiba Ibn Hadj Mohamed** | Lost & Found Animals | Campagnes de collecte, enregistrement des dons, parcours des donateurs |
| **Mariem Abbes** | Animal Rescue | Catalogue des ressources matérielles, catégories et stock |
| **Eya Gobji** | Adoption | Demandes de ressources, validation et workflows d'attribution |
| **Yosra Bejaoui** | Pet Marketplace & E-commerce | Parrainages, reçus et rapports de campagne |
| **Mayssem Jihene Rezgui** | VetCare | Intégration, coordination des API, tests et appui au déploiement |

Le service **Donation & Resource Management** est un seul microservice déployable avec une seule base, même si les cinq membres y contribuent.

---

## 🔀 Règles de travail Git

- `main` : version stable. `develop` : intégration des services.
- Une branche par fonctionnalité, par exemple `feature/adoption-candidatures`.
- Service collectif : une branche par membre et par partie, par exemple `feature/donation-campagnes`.
- Fusion dans `develop` par **pull request relue par un autre membre**.

**GitHub Projects**

- Colonnes : À faire, En cours, En revue, Terminé.
- Une issue par workflow ou endpoint (ex. « POST /api/adoptions/applications »).
- Un label par service pour filtrer le travail de chacun.
- Jalon : validation intermédiaire (séance 4).

---

## 🗓️ Planning prévisionnel

| Phase | Contenu |
|---|---|
| **1. Conception** | Architecture, diagrammes, dépôt Git, présentation |
| **2. Infrastructure** | Gateway, Eureka, Config Server, Keycloak, Docker Compose |
| **3. Développement** | Workflows essentiels de chaque microservice et du service collectif |
| **4. Intégration** | RabbitMQ, frontend, tests de bout en bout, démo |

### Principaux risques et réponses

| Risque | Réponse |
|---|---|
| Service collectif à cinq (conflits de code) | Une partie par membre, branches par fonctionnalité, revue des pull requests |
| Contrats d'API instables | Définir tôt les contrats d'API et les noms d'événements, utiliser des mocks |
| Infrastructure complexe | Poser le socle tôt (Keycloak, Eureka, Gateway), un membre en appui à l'intégration |
| Panne ou retard d'un service | RabbitMQ conserve les événements en file ; suivi des tâches et point hebdomadaire |

---

## 🚀 Démarrage rapide

Le Compose commun se trouve dans `Backend/microservices`. Sur la machine où les volumes et le réseau Docker du projet sont déjà présents, lancez depuis la racine du dépôt :

```powershell
cd Backend\microservices
docker compose config --quiet
docker compose up -d
docker compose ps
```

Les paramètres locaux requis doivent être dans `Backend/microservices/.env` (ne publiez pas ce fichier). Ce Compose réutilise les volumes de données existants et le réseau externe `pawradise-network`; sur une nouvelle machine, il faut d'abord créer/restaurer ces ressources ou adapter leurs déclarations. Évitez `docker compose down -v`, qui peut supprimer des données persistantes.

Pour lancer deux instances du service Adoption :

```powershell
docker compose up -d --scale adoption-service=2
```

**Prérequis prévus** : Java, Maven, Docker et Docker Compose, Node.js (frontend).

---

## 📚 Documentation

- 📄 Dossier technique de conception : `Documentation/`
- 🎤 Présentation du projet : `Documentation/Presentation/`
- 📐 Diagrammes (cas d'utilisation, classes, architecture, carte des contextes) : `Documentation/Diagrams/`
- 📖 Documentation des API : Swagger / OpenAPI (exposée par chaque microservice)

---

## 📄 Licence

Projet académique : *à préciser*.
