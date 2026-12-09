# DevOps — déploiement local (Minikube)

Ce dossier contient les manifests Kubernetes et la configuration Nagios. Le déploiement se fait avec **Kustomize + `kubectl apply -k`** : il n'y a pas d'Argo CD (décision 2026-12-08).

## 1. Architecture

| Composant | Objet Kubernetes | Service | Port |
|---|---|---|---|
| Edge Nginx (point d'entrée unique, même origine) | Deployment `rdv-nginx` | `rdv-nginx` (NodePort **30080**) | Service 80 → nodePort 30080 → conteneur 8080 (image `nginx-unprivileged`) |
| Frontend React | Deployment `rdv-frontend` | `rdv-frontend` (ClusterIP) | 8080 |
| API Spring Boot | Deployment `rdv-backend` (2 réplicas) | `rdv-backend` (ClusterIP) | 8080 |
| PostgreSQL 16 | StatefulSet `rdv-postgres` (PVC 2Gi) | `rdv-postgres` / `rdv-postgres-headless` | 5432 |

Namespace : `rdv`. ConfigMap : `rdv-config`. Secret : `rdv-secrets` (créé à la main, §3).

Tous les conteneurs exécutent `runAsNonRoot: true`, `allowPrivilegeEscalation: false` et
`capabilities.drop: [ALL]` : backend `uid 100` (utilisateur `app` de l'image), frontend et edge
`uid 101` (`nginx-unprivileged`), PostgreSQL `uid/gid 70` avec `fsGroup: 70` pour le PVC.

Tout le trafic passe par l'edge Nginx : `/api` est proxifié vers `rdv-backend:8080`, `/` vers `rdv-frontend:8080`, `/healthz` répond `200 ok` et `/actuator` est bloqué. L'API et la base ne sont pas exposées hors du cluster : il n'y a donc pas de CORS à configurer.

## 2. Prérequis

- Docker et Minikube avec le pilote `docker` : `minikube start --driver=docker`.
- Le addon `metrics-server` : `minikube addons enable metrics-server`.
- `kubectl` (Kustomize est intégré à kubectl, aucune installation supplémentaire).
- Les paquets GHCR publics `ghcr.io/azdin2002/rdv-backend` et `ghcr.io/azdin2002/rdv-frontend` (§6).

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

`namespace.yaml` est déjà listé dans `kustomization.yaml`, mais l'appliquer en premier permet de créer le Secret **avant** les pods : aucun pod ne passe par `CreateContainerConfigError` au premier démarrage. Le reste de l'ordre vient du kustomization : configmap, postgres, backend, frontend, nginx-configmap, nginx. Le fichier `devops/kubernetes/secret.example.yaml` est un modèle **non appliqué** : il n'est pas listé dans `kustomization.yaml`.

## 4. Le Secret `rdv-secrets` (obligatoire)

La commande du §3 crée le Secret avec les quatre clés lues par les manifests et par l'API : `DB_USERNAME` et `DB_PASSWORD` (Postgres et API), `DEMO_TOKEN` (`/api/demo/cpu`) et `APP_ADMIN_BOOTSTRAP_PASSWORD` (premier compte admin). Remplacez `CHANGE_ME` par vos valeurs **hors du dépôt** et ne les committez jamais. Le nom du premier administrateur (`APP_ADMIN_BOOTSTRAP_USERNAME: "rdv-admin"`) vient de la ConfigMap, pas du Secret.

Vérification : `kubectl -n rdv get pods -w` → tous les pods `Running` et `Ready`. Si un pod est en `CreateContainerConfigError`, c'est que le Secret `rdv-secrets` est absent ou incomplet (§8).

## 5. Ouvrir l'application

```bash
minikube service -n rdv rdv-nginx --url
```

Ouvrez l'URL affichée : c'est le seul point d'entrée. `/healthz` doit répondre `200 ok`, `/api/services` un JSON, `/actuator/health` un `404`.

## 6. Images et registre (GHCR)

Les images sont publiées sur **GitHub Container Registry**, pas Docker Hub : `ghcr.io/azdin2002/rdv-backend` et `ghcr.io/azdin2002/rdv-frontend`. Les deux paquets doivent être **publics** : GitHub → onglet **Packages** du dépôt → paquet `rdv-backend` puis `rdv-frontend` → **Package settings** → **Visibility** → **Public**. Ainsi le cluster n'a besoin d'aucun secret de pull ; les blocs `imagePullSecrets` commentés ont été retirés des manifests.

CI : à chaque merge/push sur `main`, une fois les tests et l'intégration multi-instance réussis, le job `publish-images` se connecte à `ghcr.io` avec `GITHUB_TOKEN` et pousse deux tags : `sha-<40 hex>` et `latest`. Les manifests **n'utilisent jamais `latest`**.

Pour déployer une nouvelle image, éditer la ligne `newTag:` correspondante dans `devops/kubernetes/kustomization.yaml` (backend et/ou frontend) avec le tag `sha-<40 hex>` publié, puis relancer :

```bash
kubectl apply -k devops/kubernetes
```

Kustomize remplace le tag des lignes `image:` de `backend.yaml` et `frontend.yaml`. Si vous modifiez aussi ces lignes, gardez exactement le même tag pour éviter toute contradiction.

## 7. Réglages propres à la démo

- `devops/kubernetes/configmap.yaml` : `DEMO_ENABLED: "true"` (environnement de démo) — sinon `/api/demo/cpu` répond 404.
- `DEMO_TOKEN` vient du Secret (§4) et doit être envoyé dans l'en-tête `X-Demo-Token`. Ne jamais le mettre dans un fichier versionné.
- `SESSION_COOKIE_SECURE: "false"` est conservé **uniquement** parce que Minikube est en HTTP simple. En HTTPS, repasser à `"true"`.

## 8. Dépannage

| Symptôme | Cause probable | Action |
|---|---|---|
| `ImagePullBackOff` sur `rdv-backend` / `rdv-frontend` | Paquet GHCR privé ou tag `sha-...` inexistant | Mettre le paquet en public (§6) ; vérifier que `newTag` correspond à un tag réellement poussé par la CI |
| `CreateContainerConfigError` | Secret `rdv-secrets` absent ou clé manquante | Créer le Secret avec les quatre clés du §3, puis `kubectl -n rdv describe pod` |
| Pod `Pending` | Minikube arrêté, ressources insuffisantes ou PVC 2Gi non liée | `minikube status`, `minikube start --driver=docker` si besoin, `kubectl -n rdv describe pod` |

## 9. Ce qui reste manuel (et pourquoi)

Un agent ne peut pas démarrer Minikube, appliquer des objets dans un cluster, créer un Secret avec de vraies valeurs, changer la visibilité d'un paquet GitHub ni ouvrir un navigateur. Ces étapes (§2–§5, visibilité en §6, choix du jeton en §7) sont donc exécutées par une personne. La preuve « suivre le README seul, tous les pods Ready » est un contrôle manuel : **non vérifié par l'agent**.
