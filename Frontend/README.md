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

## Organisation

`src/api/http.ts` centralise fetch, erreurs et détection des indisponibilités. `src/ui/App.tsx` contient la navigation et les pages de module, les données sont interrogées via TanStack Query. Le contrat documenté se trouve dans `docs/API-CONTRACT.md`.

Le backend ne fournit pas de mécanisme d’authentification. Le profil local conserve nom, e-mail et téléphone dans le navigateur; il n’identifie pas l’utilisateur auprès des microservices. Les fonctions qui nécessitent cette identité restent indisponibles.

Pour ajouter un module, documenter d’abord ses routes/DTO dans `docs/API-CONTRACT.md`, puis ajouter sa route de gateway, ses fonctions typées dans `src/api/` et ses écrans React, avec états de chargement, vide et erreur.
