# DevOps — déploiement local (Minikube)

Ce dossier contient les manifests Kubernetes, le test de charge k6, la configuration Nagios et le guide de démonstration. Le déploiement se fait avec **Kustomize + `kubectl apply -k`** : il n'y a pas d'Argo CD (décision 2026-12-08).

## 1. Architecture

| Composant | Objet Kubernetes | Service | Port |
|---|---|---|---|
| Edge Nginx (point d'entrée unique, même origine) | Deployment `rdv-nginx` | `rdv-nginx` (NodePort **30080**) | Service 80 → nodePort 30080 → conteneur 8080 (image `nginx-unprivileged`) |
| Frontend React | Deployment `rdv-frontend` | `rdv-frontend` (ClusterIP) | 8080 |
| API Spring Boot | Deployment `rdv-backend` (2 réplicas initiaux, HPA 2–5) | `rdv-backend` (ClusterIP) | 8080 |
| PostgreSQL 16 | StatefulSet `rdv-postgres` (PVC 2Gi) | `rdv-postgres` / `rdv-postgres-headless` | 5432 |

Namespace : `rdv`. ConfigMap : `rdv-config`. Secret : `rdv-secrets` (créé à la main, §3). Autoscaler : `HorizontalPodAutoscaler` `rdv-backend` (`hpa.yaml`, `autoscaling/v2`, min 2, max 5, cible CPU 50 %).

Tous les conteneurs exécutent `runAsNonRoot: true`, `allowPrivilegeEscalation: false` et
`capabilities.drop: [ALL]` : backend `uid 100` (utilisateur `app` de l'image), frontend et edge
`uid 101` (`nginx-unprivileged`), PostgreSQL `uid/gid 70` avec `fsGroup: 70` pour le PVC.

Tout le trafic passe par l'edge Nginx (`nginx-configmap.yaml`) :
- `/api` est proxifié vers `rdv-backend:8080`, `/` vers `rdv-frontend:8080` (même origine, aucune configuration CORS côté backend) ;
- `/healthz` répond `200 ok`, `/actuator` et `/actuator/` répondent `404` ;
- limitation de débit (`429`) sur `POST /api/admin/login` (5 r/min, burst 3), `/api/bookings`, `/api/bookings/lookup` et `/api/bookings/cancel` (10 r/min, burst 5 chacun) ; aucune limite sur `/healthz`, `/api/demo/` ni le catalogue (limites locales à chaque pod `rdv-nginx` : elles se multiplient par le nombre de réplicas de l'edge) ;
- en-têtes de sécurité (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Content-Security-Policy` autorisant Google Fonts) et limite de corps `64k`.

## 2. Prérequis

- Docker et Minikube avec le pilote `docker` (`--cpus=4 --memory=6g` recommandés pour l'autoscaling HPA sous k6) :
  ```bash
  minikube start --driver=docker --cpus=4 --memory=6g
  ```
- Le addon `metrics-server` (requis pour le HPA et `kubectl top pods`) :
  ```bash
  minikube addons enable metrics-server
  ```
- `kubectl` (Kustomize est intégré à `kubectl`, aucune installation supplémentaire).
- Les paquets GHCR publics `ghcr.io/azdin2002/rdv-backend` et `ghcr.io/azdin2002/rdv-frontend` (§6).
- Optionnel selon le scénario : `k6` ou Docker (`grafana/k6`) pour le test de charge (§8), Nagios Core + `nagios-plugins` pour la supervision (§9).

## 3. Appliquer les manifests (ordre recommandé)

Depuis la racine du dépôt, dans cet ordre :

```bash
kubectl apply -f devops/kubernetes/namespace.yaml
kubectl create secret generic rdv-secrets -n rdv \
  --from-literal=DB_USERNAME=CHANGE_ME \
  --from-literal=DB_PASSWORD=CHANGE_ME \
  --from-literal=DEMO_TOKEN=CHANGE_ME \
  --from-literal=APP_ADMIN_BOOTSTRAP_PASSWORD=CHANGE_ME
kubectl apply -k devops/kubernetes
```

`namespace.yaml` est déjà listé dans `kustomization.yaml`, mais l'appliquer en premier permet de créer le Secret **avant** les pods : aucun pod ne passe par `CreateContainerConfigError` au premier démarrage. Le reste de l'ordre vient du `kustomization.yaml` : `configmap`, `postgres`, `backend`, `hpa`, `frontend`, `nginx-configmap`, `nginx`. Le fichier `devops/kubernetes/secret.example.yaml` est un modèle **non appliqué** : il n'est pas listé dans `kustomization.yaml`.

Au premier démarrage, l'API exécute les migrations Flyway (`startupProbe` jusqu'à 30 × 10 s). Suivre l'état avec :

```bash
kubectl -n rdv get pods -w
kubectl -n rdv get hpa
```

## 4. Le Secret `rdv-secrets` (obligatoire)

La commande du §3 crée le Secret avec les quatre clés lues par les manifests et par l'API : `DB_USERNAME` et `DB_PASSWORD` (Postgres et API), `DEMO_TOKEN` (`/api/demo/cpu`) et `APP_ADMIN_BOOTSTRAP_PASSWORD` (premier compte admin). Remplacez `CHANGE_ME` par vos valeurs **hors du dépôt** et ne les committez jamais. Le nom du premier administrateur (`APP_ADMIN_BOOTSTRAP_USERNAME: "rdv-admin"`) vient de la ConfigMap, pas du Secret.

Vérification : `kubectl -n rdv get pods -w` → tous les pods `Running` et `Ready`. Si un pod est en `CreateContainerConfigError`, c'est que le Secret `rdv-secrets` est absent ou incomplet (§10).

## 5. Ouvrir et vérifier l'application

```bash
export BASE_URL="$(minikube service -n rdv rdv-nginx --url)"
echo "$BASE_URL"
```

Vérifications rapides depuis la ligne de commande :

```bash
curl -i "$BASE_URL/healthz"          # attendu : HTTP 200, corps "ok"
curl -i "$BASE_URL/api/services"     # attendu : HTTP 200, JSON
curl -i "$BASE_URL/actuator/health"  # attendu : HTTP 404 (bloqué par l'edge)
curl -sI "$BASE_URL/booking/lookup"  # attendu : HTTP 200 (fallback SPA) + en-têtes CSP/sécurité
```

Test rapide du rate limit (`429`) :

```bash
for i in $(seq 1 15); do
  curl -s -o /dev/null -w '%{http_code}\n' -X POST "$BASE_URL/api/admin/login" \
    -H 'Content-Type: application/json' -d '{}'
done
# Les premières requêtes répondent 403 (CSRF) puis les suivantes 429 ; /healthz reste à 200.
```

> **Note sur les données initiales (`SPRING_PROFILES_ACTIVE=prod`) :** le profil `prod` n'insère aucun service ni créneau de démonstration. Connectez-vous sur `$BASE_URL/admin/login` avec l'identifiant `rdv-admin` et le mot de passe `APP_ADMIN_BOOTSTRAP_PASSWORD` du Secret pour créer au moins un service et des créneaux futurs avant de tester une réservation côté visiteur.

## 6. Images et registre (GHCR)

Les images sont publiées sur **GitHub Container Registry**, pas Docker Hub : `ghcr.io/azdin2002/rdv-backend` et `ghcr.io/azdin2002/rdv-frontend`. Les deux paquets doivent être **publics** : GitHub → onglet **Packages** du dépôt → paquet `rdv-backend` puis `rdv-frontend` → **Package settings** → **Visibility** → **Public**. Ainsi le cluster n'a besoin d'aucun secret de pull ; les blocs `imagePullSecrets` commentés ont été retirés des manifests.

CI (`.github/workflows/ci.yml`) : sur chaque PR, la CI exécute `backend-tests`, `frontend-tests`, `docker-build` puis `integration-multi-instance`. À chaque push sur `main`, le job `publish-images` se connecte à `ghcr.io` avec `GITHUB_TOKEN` et pousse deux tags : `sha-<40 hex>` et `latest`. Les manifests **n'utilisent jamais `latest`**.

Pour déployer une nouvelle image, éditer la ligne `newTag:` correspondante dans `devops/kubernetes/kustomization.yaml` (backend et/ou frontend) avec le tag `sha-<40 hex>` publié, puis relancer :

```bash
kubectl apply -k devops/kubernetes
```

Kustomize remplace le tag des lignes `image:` de `backend.yaml` et `frontend.yaml`. Si vous modifiez aussi ces lignes, gardez exactement le même tag pour éviter toute contradiction.

## 7. Réglages propres à la démo

- `devops/kubernetes/configmap.yaml` : `DEMO_ENABLED: "true"` (environnement de démo) — sinon `/api/demo/cpu` répond 404.
- `DEMO_TOKEN` vient du Secret (§4) et doit être envoyé dans l'en-tête `X-Demo-Token`. Ne jamais le mettre dans un fichier versionné.
- `SESSION_COOKIE_SECURE: "false"` est conservé **uniquement** parce que Minikube est en HTTP simple. En HTTPS, repasser à `"true"`.

## 8. Autoscaling (HPA) et test de charge k6

Le HPA (`devops/kubernetes/hpa.yaml`) cible le Deployment `rdv-backend` (`minReplicas: 2`, `maxReplicas: 5`, cible CPU `50 %` sur la request `200m`).

Procédure complète dans [`devops/k6/README.md`](k6/README.md). En résumé :

```bash
export BASE_URL="$(minikube service -n rdv rdv-nginx --url)"
export DEMO_TOKEN=CHANGE_ME   # même valeur que dans rdv-secrets
k6 run devops/k6/load.js
```

Dans un autre terminal : `kubectl -n rdv get hpa -w` et `kubectl -n rdv get pods -w`. Ne pas relancer `kubectl apply -k devops/kubernetes` pendant le test de charge (cela réinitialise `replicas: 2`).

## 9. Supervision Nagios

Nagios Core supervise le nœud, les pods du namespace `rdv`, `GET /healthz` et `GET /api/services` à travers l'edge Nginx (`rdv-nginx`).

Procédure complète dans [`devops/nagios/README.md`](nagios/README.md). En résumé :

1. Créer le ServiceAccount et les permissions RBAC en lecture seule dans le cluster :
   ```bash
   kubectl apply -f devops/nagios/rbac.yaml
   ```
2. Installer le plugin `devops/nagios/plugins/check_kubernetes`, la configuration `devops/nagios/conf/kubernetes.cfg`, le kubeconfig de `nagios-monitor` dans `/var/lib/nagios/.kube/config` et les macros `$USER3$` / `$USER4$` dans `/etc/nagios4/resource.cfg`.
3. Valider et redémarrer : `sudo nagios4 -v /etc/nagios4/nagios.cfg && sudo systemctl restart nagios4`.

## 10. Dépannage

| Symptôme | Cause probable | Action |
|---|---|---|
| `ImagePullBackOff` sur `rdv-backend` / `rdv-frontend` | Paquet GHCR privé ou tag `sha-...` inexistant | Mettre le paquet en public (§6) ; vérifier que `newTag` correspond à un tag réellement poussé par la CI |
| `CreateContainerConfigError` | Secret `rdv-secrets` absent ou clé manquante | Créer le Secret avec les quatre clés du §3, puis `kubectl -n rdv describe pod` |
| Pod `Pending` | Minikube arrêté, ressources insuffisantes ou PVC 2Gi non liée | `minikube status`, `minikube start --driver=docker --cpus=4 --memory=6g` si besoin, `kubectl -n rdv describe pod` |
| HPA `TARGETS <unknown>/50%` | Addon `metrics-server` non activé ou encore en démarrage | `minikube addons enable metrics-server`, attendre ~60 s puis `kubectl top pods -n rdv` |
| k6 reçoit `401` ou `404` sur `/api/demo/cpu` | `DEMO_TOKEN` différent du Secret (`401`) ou `DEMO_ENABLED=false` (`404`) | Vérifier `export DEMO_TOKEN=...` et `devops/kubernetes/configmap.yaml` |
| Edge Nginx répond `502` | Pods `rdv-backend` à `0` réplica ou non `Ready` | `kubectl -n rdv get pods` et `kubectl -n rdv logs deploy/rdv-backend` |

## 11. Démonstration et contrôles manuels

Le déroulé minuté de la soutenance, le Plan B (captures et repli local) et la liste complète des contrôles manuels à cocher sont dans [`devops/DEMO.md`](DEMO.md).

Un agent ne peut pas démarrer Minikube, appliquer des objets dans un cluster, créer un Secret avec de vraies valeurs, changer la visibilité d'un paquet GitHub, lancer Nagios ni ouvrir un navigateur. Ces étapes restent exécutées et validées manuellement par un membre de l'équipe.
