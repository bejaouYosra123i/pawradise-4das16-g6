# Vérification Phase 2

## Adoption — 20 décembre 2026

Tentatives depuis l’environnement de travail (toutes refusées immédiatement sur TCP `localhost:8888`):

| Requête | Résultat |
|---|---|
| `GET http://localhost:8888/adoption/api/annonces` | connexion refusée |
| `GET http://localhost:8888/lost-found/api/lost-reports` | connexion refusée |
| `GET http://localhost:8888/rescue/api/rescue/requests` | connexion refusée |
| `GET http://localhost:8888/vetcare/api/vetcare/appointments` | connexion refusée |
| `GET http://localhost:8888/marketplace/api/products` | connexion refusée |
| `GET http://localhost:8888/donation/api/donations/campaigns` | connexion refusée |

Le gateway a ensuite été démarré comme autorisé avec `mvn -pl api-gateway clean spring-boot:run "-Dmaven.test.skip=true"`. Le premier démarrage sans `clean` a détecté des classes compilées périmées et une ambiguïté `/fallback/ms` entre `tn.esprit.gateway.apigateway.FallbackController#fallback()` (source supprimée dans l’état de travail existant) et `tn.esprit.gateway.apigateway.controller.FallbackController#fallback()`. Après nettoyage, cette ambiguïté a disparu, mais Eureka `localhost:8761` et `localhost:8762` ne répondaient pas. Le gateway ne s’est pas rendu accessible sur 8888. Aucune réponse métier ni exemple de JSON provenant d’un service n’a donc pu être recueilli.

### Contrat Adoption lu dans le code source

`AnnonceAdoptionController`: `id` (Long, généré), `idAnimal` (String requis non blanc), `idRefuge` (String requis non blanc), `description` (String nullable, colonne longueur 2000), `dateAnnonce` (LocalDate nullable à la création, renseignée par le service), `disponible` (boolean, défaut true). `candidatures` est ignoré par Jackson.

`CandidatureController`: `id` (Long, généré), `idCandidat` (String requis non blanc), `message` (String nullable, max colonne 2000), `dateDepot` (LocalDate fixée à la création), `statut` (`EN_ATTENTE`, `EN_EXAMEN`, `APPROUVEE`, `REFUSEE`, `ANNULEE`; création forcée à `EN_ATTENTE`). Relations `annonce`, `evaluations`, `rencontres` et `contrat` ignorées par Jackson.

Réponses déclarées par les types/controllers (forme issue du code, pas un payload live):

```json
{"id":1,"idAnimal":"A-1","idRefuge":"R-1","description":"...","dateAnnonce":"2026-12-20","disponible":true}
```

```json
{"id":1,"idCandidat":"demo-...","message":"...","dateDepot":"2026-12-20","statut":"EN_ATTENTE"}
```

`AnnonceDetailsDto`: mêmes champs annonce + `nombreCandidatures` (long), `rapportLostAndFound` (ReportDto nullable), `origine` (String). `CandidatureService.changerStatut` n’autorise que `EN_ATTENTE → EN_EXAMEN|ANNULEE` et `EN_EXAMEN → APPROUVEE|REFUSEE|ANNULEE`; autres transitions donnent 409.

### Tests locaux

Voir les résultats de `npm run build`, `npm run lint`, `npm test` dans la session. Les tests d’API mockent `fetch` uniquement dans le test; le client d’exécution appelle exclusivement le gateway.
