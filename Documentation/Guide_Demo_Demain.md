# Plan de démonstration — Soutenance Validation 2 (PAWRADISE)

## 1. Comptes de test Keycloak (`realm-pawradise.json`)

| Username | Mot de passe | Rôles | Usage démo |
| :--- | :--- | :--- | :--- |
| `testuser` | `test` | `USER` | Dons, lecture, test `403` sur routes admin / `DELETE` |
| `buyer1` | `buyer` | `USER`, `BUYER` | Panier, commande, paiement, livraison Marketplace |
| `seller1` | `seller` | `USER`, `BUYER`, `SELLER` | Tableau de bord vendeur, produits, stock bas (`#7`) |
| `adminuser` | `admin` | `ADMIN`, `USER` | Validation vendeurs, catégories, `DELETE`, livraisons |
| `rescueuser` | `rescue` | `RESCUE_SERVICE`, `USER` | Scénarios Animal Rescue |

---

## 2. Vérification automatique avant le jury (10 s)

```powershell
cd C:\Users\yosra\pawradise-4das16-g6
.\scripts\verify-demo.ps1
```

---

## 3. URLs à ouvrir avant le passage

- **Eureka 1 (Load Balancing) :** http://localhost:8761 (`MARKETPLACE` × 2, `DONATION-SERVICE` × 2, `EUREKA-SERVER` × 2)
- **Eureka 2 :** http://localhost:8762
- **Swagger agrégé (via Gateway) :** http://localhost:8888/swagger-ui.html
- **Frontend React :** http://localhost:5173/boutique · `/dons` · `/sauvetage` · `/vetcare` · `/perdus`
- **Keycloak Admin :** http://localhost:8180/admin (realm `pawradise`)
- **Prometheus (7/7 UP) :** http://localhost:9090/targets
- **Grafana (5/5 dashboards) :** http://localhost:3001/dashboards (`admin` / `admin`)

---

## 4. Déroulé recommandé (15 min démo)

1. **Architecture & Infrastructure (2 min) :** montrer Eureka (`8761`), expliquer `lb://`, la Gateway (`8888`) et les 2 instances de `marketplace-service` / `donation-service`.
2. **Scénario métier complet depuis le Front-end (5 min) :**
   - Page **Shop** (`/boutique`) avec photos studio réelles et filtre par collection (`Nutrition` / `Accessories`).
   - **Sign up** (thème custom PAWRADISE) ou **Sign in** avec `buyer1` / `seller1` / `adminuser`.
   - Parcours **Panier → Commande → Suivi de livraison** + page **Donations & Resources** (`/dons`).
3. **Sécurité Keycloak (`401` / `200` / `403` / `204`) (3 min) :** lancer `.\scripts\verify-demo.ps1` ou les commandes de [Guide_Test_Keycloak_Pawradise.md](Guide_Test_Keycloak_Pawradise.md).
4. **Résilience / Panne d'un service (2 min) :**
   ```cmd
   docker stop microservices-marketplace-service-1 microservices-marketplace-service-2
   curl -i http://localhost:8888/marketplace/api/products
   docker start microservices-marketplace-service-1 microservices-marketplace-service-2
   ```
   *(Montre le fallback JSON `503` du Circuit Breaker `marketplaceCB`.)*
5. **Valeur ajoutée (3 min) :** Prometheus (`7/7 up`), Grafana (`5/5 dashboards`), GitHub Actions CI (`PAWRADISE CI`), et manifestes Kubernetes (`k8s/donation/`).
