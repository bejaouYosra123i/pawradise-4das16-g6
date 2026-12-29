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

## Lost & Found request A–F (20 Dec 2026)

### Implemented and locally verified

- A: Added `src/i18n/en.ts`, changed the main navigation and home copy to English, and formatted report dates and displayed distances with `en-GB`. Added `useCurrentUser()` as the reporter identity seam over the local profile.
- B: Reworked report cards into a responsive framed grid with a large 4:3 photo/illustration area, lost/found pill, local save heart, urgent accent/ribbon, pastel animal tiles, detail action and overflow edit/delete menu. Added the countdown chip when a medical deadline is present.
- D: Added the additive upload controller and ignored `uploads/`. `photoUrl` is a plain `String` (no length limit annotation). The controller accepts JPEG/PNG/WebP up to 5 MB, uses random filenames, serves the same resource with content type and cache headers, and returns a gateway URL. Frontend upload helper posts to `/api/lost-found/api/uploads`.
- Frontend production build passed; existing tests passed (3 files, 5 tests); ESLint passed earlier in this task.
- Backend `mvn -pl lost-and-found-service -DskipTests compile` passed.

### Partial / blocked

- A is partial: adoption, the other module pages, profile, some accessibility text, errors and detail strings still contain French; not every UI string has been centralized and the document title is unchanged.
- B is partial: the toolbar still lacks species/status/sort/view controls, counts on each tab, page-size selection, URL state and full requested empty/skeleton details. No responsive screenshot pass was possible.
- C is partial: the existing single-form editor remains; there is no three-step wizard, species/breed/color selection system, map picker, geocoding or image drag/drop and resize workflow.
- E is partial: existing detail, sightings, claims and matches remain, but the requested route `/perdus/:id`, map, timeline, sticky actions and share flow are not complete.
- F is partial: existing module integration tests pass, but dedicated pagination and wizard-step component tests and screenshots are absent.
- Leaflet was not present in `node_modules`; installing it did not complete in the restricted network environment. No interactive map is claimed.
- Live gateway verification remains unavailable as recorded above.

### Manual checklist for the completed paths

1. Open `/perdus`; confirm responsive report cards, photo fallback, urgent ribbon, save toggle and local persistence.
2. Create a lost report and a found report using existing forms; check submitted payloads in the service.
3. Open detail and exercise sightings, claims, matches, status, handover, edit and delete actions.
4. Once the gateway/service is available, upload JPEG, PNG and WebP files below 5 MB; verify the returned `/lost-found/api/uploads/{filename}` URL displays in a report. Verify unsupported types and files over 5 MB are rejected.

Requested map picking, geocoding, wizard steps, filtering/sorting/pagination variants and screenshots cannot be manually checked because those paths are not implemented.
