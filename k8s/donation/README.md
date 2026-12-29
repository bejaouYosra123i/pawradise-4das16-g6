# Kubernetes — `donation-service` (Orchestration, Load Balancing & Tolérance aux pannes)

Ces manifestes déploient **`donation-service`** (`yosrabej/pawradise-donation-service:1.0`) sur Kubernetes (Docker Desktop Kubernetes, Minikube ou Kind) avec :
- **2 réplicas** par défaut + stratégie `RollingUpdate` (`maxUnavailable: 0`, `maxSurge: 1`).
- **Load balancing** interne via le `Service` ClusterIP `donation-service:8086` + `instanceId` Eureka unique par pod (`metadata.name`).
- **Tolérance aux pannes** via `readinessProbe` / `livenessProbe` sur `/health`, `PodDisruptionBudget` (`minAvailable: 1`) et `HorizontalPodAutoscaler` (2 → 5 pods à 70 % CPU).
- **Observabilité** via annotations Prometheus (`prometheus.io/scrape: "true"`, `/metrics`).

## Déploiement

```cmd
kubectl apply -f k8s/donation/namespace.yaml
kubectl apply -f k8s/donation/configmap.yaml
kubectl create secret generic donation-service-secret -n pawradise ^
  --from-literal=MONGO_URI="mongodb://donation-mongo:27017/donation_db" ^
  --from-literal=RABBITMQ_URL="amqp://<USER>:<PASSWORD>@rabbitmq:5672"
kubectl apply -f k8s/donation/deployment.yaml
kubectl apply -f k8s/donation/service.yaml
kubectl apply -f k8s/donation/pdb.yaml
kubectl apply -f k8s/donation/hpa.yaml
```

## Vérification Load Balancing & Tolérance aux pannes

```cmd
kubectl get pods,svc,hpa,pdb -n pawradise

REM Simuler la panne d'un pod -> Kubernetes le recrée automatiquement (auto-healing)
kubectl delete pod -n pawradise -l app=donation-service --field-selector=status.phase=Running
kubectl get pods -n pawradise -w

REM Mise à l'échelle manuelle (load balancing)
kubectl scale deployment/donation-service -n pawradise --replicas=3
```
