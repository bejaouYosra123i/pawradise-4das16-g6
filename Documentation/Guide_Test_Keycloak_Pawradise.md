# Guide de test Keycloak + Docker — PAWRADISE (Marketplace & Donation)

Référence : **Guide Keycloak + Docker — Microservices | Page 4 / 4** (adapté au realm `pawradise`, au client public `pawradise-frontend`, à la Gateway `:8888`, à `marketplace-service` et à `donation-service`).

> [!IMPORTANT]
> Ne jamais committer de mot de passe ou de `client_secret` réel dans Git. Les identifiants utilisés ci-dessous sont uniquement des comptes de démonstration locaux à créer / adapter dans Keycloak (`http://localhost:8180`).

---

## 1. Vérification du realm et de l'émetteur (`iss`)

```bash
curl -s http://localhost:8180/realms/pawradise/.well-known/openid-configuration | jq -r '.issuer, .jwks_uri'
```

Sortie attendue :
- `http://localhost:8180/realms/pawradise`
- `http://localhost:8180/realms/pawradise/protocol/openid-connect/certs`

Dans Docker Compose ([docker-compose.yml](../Backend/microservices/docker-compose.yml)) :
- `keycloak` démarre avec `start-dev --import-realm` et monte [realm-pawradise.json](../realm-pawradise.json) en lecture seule (sans écraser un realm déjà existant).
- `api-gateway`, `marketplace-service` et `donation-service` attendent `keycloak: condition: service_healthy`.
- Validation du claim `iss` :
  - `ISSUER_URI = http://localhost:8180/realms/pawradise`
  - `JWK_SET_URI = http://keycloak:8080/realms/pawradise/protocol/openid-connect/certs`

---

## 2. Obtenir un jeton et tester les droits (`9.2` & `9.3` du guide)

### Obtenir un jeton acheteur (`BUYER`) et un jeton administrateur (`ADMIN`)

**Bash :**
```bash
TOKEN=$(curl -s http://localhost:8180/realms/pawradise/protocol/openid-connect/token \
  -d "grant_type=password" -d "client_id=pawradise-frontend" \
  -d "username=<BUYER_USER>" -d "password=<BUYER_PASSWORD>" | jq -r .access_token)

ADMIN=$(curl -s http://localhost:8180/realms/pawradise/protocol/openid-connect/token \
  -d "grant_type=password" -d "client_id=pawradise-frontend" \
  -d "username=<ADMIN_USER>" -d "password=<ADMIN_PASSWORD>" | jq -r .access_token)
```

### Appels de test via la Gateway (`http://localhost:8888`)

```bash
# Catalogue public Marketplace (sans jeton) -> 200 OK
curl -i http://localhost:8888/marketplace/api/products

# Routes privées sans jeton -> 401 Unauthorized
curl -i http://localhost:8888/marketplace/api/sellers
curl -i http://localhost:8888/donation/api/donations/campaigns

# Avec jeton BUYER : lectures / opérations autorisées -> 200 OK
curl -i http://localhost:8888/donation/api/donations/campaigns \
  -H "Authorization: Bearer $TOKEN"

# Avec jeton BUYER : action ADMIN (DELETE / route admin) -> 403 Forbidden
curl -i -X DELETE http://localhost:8888/donation/api/donations/campaigns/<ID> \
  -H "Authorization: Bearer $TOKEN"
curl -i http://localhost:8888/marketplace/api/sellers \
  -H "Authorization: Bearer $TOKEN"

# Avec jeton ADMIN : action ADMIN -> 200 / 204
curl -i http://localhost:8888/marketplace/api/sellers \
  -H "Authorization: Bearer $ADMIN"
curl -i -X DELETE http://localhost:8888/donation/api/donations/campaigns/<ID> \
  -H "Authorization: Bearer $ADMIN"
```

### Vérification directe de `donation-service` (`http://localhost:8086`)

Le middleware [auth.js](../Backend/microservices/donation-service/middleware/auth.js) valide la signature RS256/ES256 via JWKS Keycloak, l'expiration (`exp`), le claim `iss` et les rôles (`realm_access.roles`), même si quelqu'un contourne la Gateway :

- `GET /health` et `GET /v3/api-docs` → `200 OK` (public)
- `/api/**` sans jeton → `401 Unauthorized`
- `/api/**` avec jeton expiré ou mauvais `iss` → `401 Unauthorized`
- `DELETE /api/**` avec jeton `BUYER` / `USER` → `403 Forbidden`
- `DELETE /api/**` avec jeton `ADMIN` → `204 No Content` (ou `404` si ID inexistant)
- `POST /api/donations/campaigns/:id/spend` et `/refund` → `ADMIN` ou `DONATION_SERVICE` uniquement (`403` sinon)

### Résultat attendu (tableau de validation)

| Appel | Code attendu |
| :--- | :--- |
| Catalogue public Marketplace (`GET /marketplace/api/products`) | `200 OK` |
| Route protégée sans jeton (Marketplace ou Donation) | `401 Unauthorized` |
| Route protégée avec jeton `BUYER` (lecture / création autorisée) | `200` / `201` |
| `DELETE` ou route admin avec jeton `BUYER` | `403 Forbidden` |
| `DELETE` avec jeton `ADMIN` | `204 No Content` |
| `GET` admin (`GET /marketplace/api/sellers`) avec jeton `ADMIN` | `200 OK` |

---

## Annexe — Configurer le realm à la main (console Keycloak)

Si vous préférez l'interface à l'import automatique (`--import-realm`), sur `http://localhost:8180` :

1. **Créer le realm :** menu des realms → **Create realm** → nom `pawradise`.
2. **Créer les rôles :** **Realm roles** → **Create role** → `USER`, `BUYER`, `SELLER`, `ADMIN`, `ADOPTION_SERVICE`, `RESCUE_SERVICE`, `DONATION_SERVICE`.
3. **Créer le client public Frontend :** **Clients** → **Create client** → OpenID Connect, Client ID `pawradise-frontend` ; activer **Standard flow** et **Direct access grants** ; **Client authentication OFF** (public).
   - **Valid redirect URIs :** `http://localhost:5173/*`, `http://localhost:3000/*`
   - **Web origins :** `http://localhost:5173`, `http://localhost:3000`
4. **Créer les utilisateurs :** **Users** → **Add user** → onglet **Credentials** (**Set password**, **Temporary OFF**) → onglet **Role mapping** :
   - Acheteur : `USER` + `BUYER`
   - Vendeur : `USER` + `BUYER` + `SELLER`
   - Administrateur : `USER` + `ADMIN`
