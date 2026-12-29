# PAWRADISE — interface React

## Installation et lancement

Node.js 20+ et npm requis.

```sh
cd Frontend
npm install
cp .env.example .env
npm run dev
```

Vite sert l’interface sur `http://localhost:5173` et relaie `/api` vers `VITE_API_BASE_URL` (défaut `http://localhost:8888`). Le navigateur n’appelle que le proxy local. Les services Java et MongoDB/Node doivent être lancés selon leur configuration du dépôt.

```sh
npm run build
npm run lint
npm test
```

## Authentification locale avec Keycloak

Le Keycloak de développement est déjà déclaré dans le Compose Marketplace. Depuis la racine du dépôt, définissez localement `KEYCLOAK_ADMIN_PASSWORD`, puis démarrez-le :

```powershell
$env:KEYCLOAK_ADMIN_PASSWORD = "<mot-de-passe-local>"
docker compose -f Backend/microservices/marketplace-service/Docker-compose.yml up -d keycloak
```

Dans `http://localhost:8180`, créez ou sélectionnez le realm `pawradise`, puis configurez le client frontend `pawradise-frontend` en client public OpenID Connect avec Standard Flow, Authorization Code et PKCE `S256`. Pour le lancement Vite, ajoutez `http://localhost:5173/*` aux URI de redirection et `http://localhost:5173` aux origines Web. Copiez `.env.example` en `.env` si les valeurs locales par défaut ne conviennent pas.

Pour Animal Rescue, créez les rôles realm `USER`, `RESCUE_SERVICE` et `ADMIN`, puis attribuez `USER` à un utilisateur ordinaire de test. Un utilisateur connecté avec `USER` peut créer une demande; les opérations de gestion exigent `RESCUE_SERVICE` ou `ADMIN`. Marketplace utilise ses propres rôles, notamment `BUYER`, `SELLER` et `DONATION_SERVICE`; ils ne sont pas requis pour Animal Rescue.

Pour les commandes Animal Rescue envoyées à Marketplace, créez aussi le client confidentiel `animal-rescue-service`, activez son compte de service et attribuez-lui le rôle realm `RESCUE_SERVICE`. Définissez son secret local comme `KEYCLOAK_ANIMAL_RESCUE_CLIENT_SECRET` dans l’environnement de lancement du service. Le secret n'est pas stocké dans Git.

Pour la synchronisation automatique du rôle realm `SELLER` lors de l'activation ou de la suspension d'une boutique par `marketplace-service` (`KeycloakAdminService`), créez manuellement dans le realm `pawradise` le client confidentiel `marketplace-admin-client` :
- **Client authentication** : activé (`publicClient: false`)
- **Service accounts roles** : activé (`serviceAccountsEnabled: true`)
- **Permissions (Service Account Roles → client `realm-management`)** : attribuez `view-realm`, `view-users` et `manage-users` (permet la lecture de `/roles/SELLER` et la mise à jour de `/users/{userId}/role-mappings/realm`).
- **Secret** : copiez le secret généré dans la variable d'environnement locale `KEYCLOAK_ADMIN_CLIENT_SECRET` au lancement de `marketplace-service` — ne le commitez jamais dans Git et ne l'ajoutez pas dans `realm-pawradise.json`.
- **Rôles utilisateurs Marketplace** : `BUYER` et `SELLER` sont déclarés dans `realm-pawradise.json` (sans suppression des rôles existants). Le rôle `SELLER` n'est jamais attribué automatiquement à tous les acheteurs : il s'accorde uniquement après validation d'une boutique par un compte `ADMIN`.

L'interface impose la connexion Keycloak et ajoute le jeton Bearer aux appels via la Gateway. La Gateway et Animal Rescue valident le jeton. L'authentification des autres microservices et la propagation de jetons par les appels Feign d'Adoption restent à configurer séparément.

## Organisation

`src/api/http.ts` centralise fetch, erreurs, jeton Bearer et détection des indisponibilités. `src/ui/App.tsx` contient la navigation et les pages de module, les données sont interrogées via TanStack Query. Le contrat documenté se trouve dans `docs/API-CONTRACT.md`.

Animal Rescue est accessible depuis **Sauvetage** (`/sauvetage`). Les visiteurs peuvent consulter les missions; les comptes `USER` peuvent envoyer un signalement; les rôles `RESCUE_SERVICE` et `ADMIN` accèdent aux demandes, équipes, ressources et opérations de mission. Ces contrôles d’interface complètent, sans remplacer, les vérifications de rôle du backend.

Pour ajouter un module, documenter d’abord ses routes/DTO dans `docs/API-CONTRACT.md`, puis ajouter sa route de gateway, ses fonctions typées dans `src/api/` et ses écrans React, avec états de chargement, vide et erreur.
