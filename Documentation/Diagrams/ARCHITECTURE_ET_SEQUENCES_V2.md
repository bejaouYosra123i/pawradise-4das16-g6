# PAWRADISE — Architecture finale et diagrammes de séquence (Validation 2)

> Ces diagrammes complètent les schémas de conception de Validation 1 présents dans ce dossier avec les ports réels, la double instance Eureka, Keycloak, MongoDB pour Donation, RabbitMQ, Prometheus/Grafana et les scénarios démontrés.

## 1. Architecture finale de déploiement

```mermaid
flowchart TB
    Browser["Frontend React (Vite :5173 / Nginx :3000)"]
    KC["Keycloak :8180 (Realm: pawradise, PKCE S256)"]
    GW["API Gateway :8888 (Spring Cloud Gateway + JWT + Resilience4j)"]
    E1["Eureka Server 1 :8761"]
    E2["Eureka Server 2 :8762"]
    MQ["RabbitMQ :5672 (UI :15672, Exchange: pawradise.events)"]

    subgraph Services["Microservices (routes lb:// via Gateway)"]
        LF["lost-and-found-service :8081"]
        AR["animal-rescue-service :8082"]
        VC["vetcare-service :8083"]
        MP1["marketplace-service :8084"]
        MP2["marketplace-service :8094 (instance2)"]
        AD["adoption-service :8085"]
        DN["donation-service :8086 (Node.js)"]
    end

    subgraph DBs["Bases dédiées (1 base par service)"]
        DB_LF[("lostfound-postgres :5440")]
        DB_AR[("animalrescue-postgres :5431")]
        DB_VC[("vetcare-db :5439")]
        DB_MP[("marketplace-db :5432")]
        DB_AD[("adoption-db :5438")]
        DB_DN[("donation-mongo :27017")]
    end

    subgraph Obs["Observabilité (optionnelle)"]
        PR["Prometheus :9090"]
        GR["Grafana :3001"]
    end

    Browser -->|"OIDC Authorization Code + PKCE"| KC
    Browser -->|"HTTP /api/** + Bearer JWT"| GW
    GW <-->|"Discovery"| E1
    GW <-->|"Discovery"| E2
    E1 <-->|"Peer replication"| E2
    GW --> LF & AR & VC & MP1 & MP2 & AD & DN
    LF --> DB_LF
    AR --> DB_AR
    VC --> DB_VC
    MP1 & MP2 --> DB_MP
    AD --> DB_AD
    DN --> DB_DN
    LF & AR & VC & MP1 & MP2 & AD & DN <--> MQ
    PR -->|"Scrape /actuator/prometheus"| MP1 & MP2
    GR --> PR
```

---

## 2. Scénario 1 — Catalogue public & authentification Keycloak (PKCE S256)

```mermaid
sequenceDiagram
    actor User
    participant React as Frontend React (:5173)
    participant KC as Keycloak (:8180)
    participant GW as API Gateway (:8888)
    participant MP as marketplace-service (:8084/:8094)

    User->>React: Ouvre /boutique
    React->>KC: check-sso (PKCE S256)
    React->>GW: GET /marketplace/api/products (sans JWT)
    GW->>MP: GET /api/products (permitAll)
    MP-->>GW: 200 OK (liste produits)
    GW-->>React: 200 OK

    User->>React: Clique sur "Sign in"
    React->>KC: Redirection Authorization Code + PKCE
    KC-->>React: Access Token JWT (realm_access.roles)
    User->>React: Demande ressource admin (/api/sellers)
    React->>GW: GET /marketplace/api/sellers (Bearer JWT BUYER)
    GW->>MP: Forward avec JWT valide
    MP-->>GW: 403 Forbidden (rôle ADMIN requis)
    GW-->>React: 403 Forbidden
```

---

## 3. Scénario 2 — Parcours Acheteur complet (Panier → Commande → Paiement → Livraison → RabbitMQ)

```mermaid
sequenceDiagram
    actor Buyer as Acheteur (BUYER)
    participant React as Frontend React
    participant GW as API Gateway (:8888)
    participant MP as marketplace-service
    participant DB as marketplace_db
    participant MQ as RabbitMQ (pawradise.events)

    Buyer->>React: Ajoute un produit au panier
    React->>GW: POST /marketplace/api/cart/{userId}/items (JWT BUYER)
    GW->>MP: Forward
    MP->>DB: Enregistre CartItem
    MP-->>React: 200 OK (CartResponse)

    Buyer->>React: Valide la commande (checkout)
    React->>GW: POST /marketplace/api/cart/{userId}/checkout
    GW->>MP: Forward
    MP->>DB: Décrémente stock (verrouillage optimiste) + crée Order & Delivery
    alt Stock <= lowStockThreshold
        MP->>MQ: Publish stock.low (StockLowEvent)
        MQ-->>MP: StockLowListener crée SellerNotification
    end
    MP-->>React: 201 Created (OrderResponse)

    Buyer->>React: Paie (CARD_TEST)
    React->>GW: POST /marketplace/api/payments/orders/{orderId}/pay
    GW->>MP: Forward
    MP->>DB: Enregistre Payment SUCCESS + Order PAID
    MP-->>React: 200 OK (PaymentResponse)
```

---

## 4. Scénario 3 — Demande de boutique vendeur & validation Admin

```mermaid
sequenceDiagram
    actor Buyer as Acheteur (BUYER)
    actor Admin as Administrateur (ADMIN)
    participant GW as API Gateway (:8888)
    participant MP as marketplace-service
    participant KC as Keycloak Admin API (:8180)

    Buyer->>GW: POST /marketplace/api/sellers (shopName, email)
    GW->>MP: Forward (JWT BUYER)
    MP-->>Buyer: 201 Created (status: PENDING)

    Admin->>GW: PUT /marketplace/api/sellers/{id}/activate (JWT ADMIN)
    GW->>MP: Forward
    MP->>KC: Client Credentials (marketplace-admin-client) -> assign role SELLER
    KC-->>MP: 204 No Content
    MP-->>Admin: 200 OK (status: ACTIVE)
```

---

## 5. Scénario 4 — Communication inter-services (RabbitMQ + RestClient LoadBalanced)

```mermaid
sequenceDiagram
    participant AD as adoption-service (:8085)
    participant MQ as RabbitMQ (pawradise.events)
    participant MP as marketplace-service (:8084)
    participant VC as vetcare-service (:8083)
    participant GW as API Gateway (:8888)

    Note over AD,MP: Flux asynchrone (RabbitMQ)
    AD->>MQ: Publish adoption.completed (AdoptionCompletedEvent)
    MQ-->>MP: AdoptionCompletedListener génère un Coupon de bienvenue

    Note over MP,VC: Flux synchrone (@LoadBalanced RestClient + JWT propagation)
    GW->>MP: GET /marketplace/api/products/recommendations/{animalId}
    MP->>AD: GET http://adoption-service/... (via Eureka)
    MP->>VC: GET http://vetcare-service/... (via Eureka)
    alt Service externe indisponible
        MP-->>GW: 503 Service Unavailable (ProblemDetail RFC 9457)
    else Succès
        MP-->>GW: 200 OK (AnimalRecommendationResponse)
    end
```
