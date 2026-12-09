# Guide de démonstration DevOps (`DEMO.md`)

Ce guide décrit la répétition et le déroulé complet de la démonstration DevOps (~12 à 15 minutes), le **Plan B** en cas d'imprévu pendant la soutenance, et la **liste complète des contrôles manuels** à cocher avant le passage devant le jury.

Prérequis : tout le déploiement suit [`devops/README.md`](README.md).

---

## 1. Préparation avant la démo (T-30 min)

Exécuter ces étapes **avant** l'arrivée du jury pour éviter toute attente inutile :

1. **Démarrer Minikube et activer `metrics-server` :**
   ```bash
   minikube start --driver=docker --cpus=4 --memory=6g
   minikube addons enable metrics-server
   ```
2. **Déployer la stack dans l'ordre du README :**
   ```bash
   kubectl apply -f devops/kubernetes/namespace.yaml
   kubectl create secret generic rdv-secrets -n rdv \
     --from-literal=DB_USERNAME=CHANGE_ME \
     --from-literal=DB_PASSWORD=CHANGE_ME \
     --from-literal=DEMO_TOKEN=CHANGE_ME \
     --from-literal=APP_ADMIN_BOOTSTRAP_PASSWORD=CHANGE_ME
   kubectl apply -k devops/kubernetes
   ```
   *(Remplacer `CHANGE_ME` par les valeurs choisies hors dépôt ; vérifier sur GitHub que `rdv-backend` et `rdv-frontend` sont publics.)*
3. **Vérifier l'état du cluster :**
   ```bash
   kubectl -n rdv get pods,svc,hpa
   kubectl top pods -n rdv
   ```
   Tous les pods doivent être `Running` et `Ready` (`rdv-postgres-0`, 2 × `rdv-backend`, `rdv-frontend`, `rdv-nginx`), et `TARGETS` du HPA doit afficher une valeur CPU (pas `<unknown>`).
4. **Récupérer l'URL d'entrée et préparer l'environnement terminal :**
   ```bash
   export BASE_URL="$(minikube service -n rdv rdv-nginx --url)"
   export DEMO_TOKEN=CHANGE_ME   # même valeur que dans rdv-secrets
   echo "$BASE_URL"
   ```
5. **Créer les données de démo via l'admin :**
   - `SPRING_PROFILES_ACTIVE=prod` n'insère pas de données initiales.
   - Ouvrir `$BASE_URL/admin/login`, se connecter avec `rdv-admin` et `APP_ADMIN_BOOTSTRAP_PASSWORD`, puis créer au moins **1 service actif** et **2 créneaux futurs**.
6. **Vérifier Nagios :**
   - S'assurer que `$USER3$` et `$USER4$` dans `/etc/nagios4/resource.cfg` correspondent à l'hôte et au port de `$BASE_URL` (voir [`devops/nagios/README.md`](nagios/README.md)).
   - Ouvrir l'interface web Nagios dans un onglet : les 4 services (`Kubernetes Node`, `Kubernetes Pods`, `Frontend healthz`, `API services`) doivent être **OK** (vert).
7. **Disposition des fenêtres conseillée :**
   - Fenêtre 1 (navigateur) : onglet application (`$BASE_URL`), onglet GitHub Actions (`.github/workflows/ci.yml`), onglet Nagios Core.
   - Terminal A : commandes `kubectl` et `curl`.
   - Terminal B (split) : `kubectl -n rdv get hpa -w` et `kubectl -n rdv get pods -w`.
   - Terminal C : prêt à lancer `k6 run devops/k6/load.js`.

---

## 2. Scénario minuté (~12 à 15 min)

| Temps | Acte | Ce qu'on montre |
|---|---|---|
| 0:00 – 2:00 | **Acte 1 — CI/CD & GHCR** | Pipeline GitHub Actions vert, publication `sha-<40>` sur GHCR, Kustomize |
| 2:00 – 4:30 | **Acte 2 — Cluster durci & Edge Nginx** | Pods non-root, probes, `/healthz`, `/actuator` bloqué (404), headers CSP, rate limit 429 |
| 4:30 – 7:30 | **Acte 3 — Parcours réservation & SPA** | Réservation, code affiché une fois, deep link `/booking/lookup`, annulation, console sans erreur CSP |
| 7:30 – 11:00 | **Acte 4 — Charge k6 + HPA** | `load.js` sur `/api/demo/cpu?ms=500`, montée CPU > 50 %, réplicas `2` → `3..5` |
| 11:00 – 13:30 | **Acte 5 — Supervision Nagios** | `scale --replicas=0` → `API services` CRITICAL (502), restauration `--replicas=2` → OK |
| 13:30 – 15:00 | **Clôture / questions** | Retour HPA à 2 réplicas (ou capture) et questions du jury |

### Acte 1 — CI/CD et publication GHCR (2 min)

- Montrer `.github/workflows/ci.yml` (ou un run vert sur `main` dans GitHub Actions) :
  1. `backend-tests` (`./mvnw verify` avec Testcontainers PostgreSQL) et `frontend-tests` (`lint`, `test`, `build`) en parallèle.
  2. `docker-build` sans push (images multi-stage : backend JRE 17 `uid 100`, frontend statique `nginx-unprivileged` `uid 101`).
  3. `integration-multi-instance` (`backend/docker-compose.test.yml` : PostgreSQL + 2 instances API derrière Nginx + smoke test frontend).
  4. `publish-images` (sur `push` vers `main` uniquement) : publie sur GHCR les tags `sha-<40 hex>` et `latest`.
- Montrer `devops/kubernetes/kustomization.yaml` : les manifests utilisent un tag `sha-...` épinglé (jamais `latest`) et `kubectl apply -k devops/kubernetes` déploie l'ensemble.

### Acte 2 — Cluster Kubernetes durci et Edge Nginx (2 min 30)

Dans le Terminal A :

```bash
kubectl -n rdv get pods,svc,hpa
```

Points à souligner :
- Tous les workloads tournent en non-root (`runAsNonRoot: true`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]` ; Postgres en `uid/gid 70` avec `fsGroup: 70` sur son PVC).
- Seul `rdv-nginx` est exposé en NodePort (`30080`) ; `rdv-backend`, `rdv-frontend` et `rdv-postgres` restent internes (`ClusterIP`).
- Contrôles HTTP via l'edge :
  ```bash
  curl -i "$BASE_URL/healthz"          # 200 ok
  curl -i "$BASE_URL/actuator/health"  # 404 (Actuator masqué)
  curl -sI "$BASE_URL/"                # X-Content-Type-Options, X-Frame-Options, Referrer-Policy, CSP
  ```
- Preuve du rate limiting Nginx (`429`) sur `/api/admin/login` (5 r/min, burst 3) tout en laissant `/healthz` à `200` :
  ```bash
  for i in $(seq 1 15); do
    curl -s -o /dev/null -w '%{http_code} ' -X POST "$BASE_URL/api/admin/login" \
      -H 'Content-Type: application/json' -d '{}'
  done; echo
  curl -s -o /dev/null -w 'healthz=%{http_code}\n' "$BASE_URL/healthz"
  ```
  *(Note : attendre ensuite ~1 minute si vous devez tester `/admin/login` depuis la même IP pendant la démo, ou réserver ce test curl en fin d'Acte 3 pour ne pas bloquer la connexion admin.)*

### Acte 3 — Parcours applicatif complet et deep link SPA (3 min)

Dans le navigateur sur `$BASE_URL` (avec DevTools → onglet **Console** ouvert brièvement) :
1. Vérifier que les polices Google Fonts et les icônes Material Symbols s'affichent et qu'il n'y a **aucune erreur CSP** en console.
2. Aller sur `/services`, choisir le service préparé puis un créneau futur (`/services/:id/slots`).
3. Remplir le formulaire de réservation (`/booking/:slotId`) → montrer la page `/booking/confirmation` avec le **code de confirmation** affiché **une seule fois**. Copier le code.
4. Tester le deep link Nginx/React en ouvrant directement `$BASE_URL/booking/lookup` dans la barre d'adresse (rafraîchir la page : `200`, pas de `404`).
5. Consulter la réservation via `POST /api/bookings/lookup`, puis l'annuler sur `/booking/cancel` (`POST /api/bookings/cancel`). Montrer que le créneau redevient libre ou que la consultation reflète l'annulation (`CANCELLED`).

### Acte 4 — Charge k6 et autoscaling HPA (3 min 30)

1. Dans le Terminal B, lancer la surveillance en continu :
   ```bash
   kubectl -n rdv get hpa -w
   # et dans un sous-volet :
   kubectl -n rdv get pods -w
   ```
2. Dans le Terminal C, lancer k6 (`devops/k6/load.js`, qui appelle `GET /api/demo/cpu?ms=500` avec `X-Demo-Token`) :
   ```bash
   k6 run devops/k6/load.js
   # ou sans k6 local :
   # docker run --rm -i --network host -e BASE_URL -e DEMO_TOKEN grafana/k6 run - < devops/k6/load.js
   ```
3. Commenter en direct :
   - montée vers 50 VUs, utilisation CPU dépassant la cible de 50 %, passage de `REPLICAS` de `2` à `3..5` (création de nouveaux pods `rdv-backend`) ;
   - seuils k6 (`http_req_failed < 1%`, `http_req_duration p95 < 2000ms`).
   - *(Si la démo dure 15 min, arrêter ou laisser finir k6 puis passer à l'Acte 5 pendant la fenêtre de refroidissement de ~5 minutes du HPA ; montrer ensuite la redescente à 2 ou la capture préparée.)*

### Acte 5 — Supervision Nagios : OK → CRITICAL → OK (2 min 30)

1. Montrer le tableau de bord Nagios avec les 4 services au vert :
   - `Kubernetes Node` (`check_kubernetes node`)
   - `Kubernetes Pods` (`check_kubernetes pods`, namespace `rdv`)
   - `Frontend healthz` (`check_http_nodeport!/healthz`)
   - `API services` (`check_http_nodeport!/api/services`)
2. Simuler la panne de l'API dans le Terminal A :
   ```bash
   kubectl -n rdv scale deploy/rdv-backend --replicas=0
   ```
3. Attendre le prochain cycle de contrôle (ou forcer un *Re-schedule the next check* dans l'UI Nagios) :
   - `API services` passe **CRITICAL** (`rdv-nginx` répond `502`, plus d'upstream `rdv-backend`) ;
   - `Frontend healthz`, `Kubernetes Node` et `Kubernetes Pods` restent **OK** (comportement documenté dans `devops/nagios/README.md` : zéro pod ne déclenche pas d'erreur `CrashLoopBackOff`/`Error`).
4. Restaurer le service :
   ```bash
   kubectl -n rdv scale deploy/rdv-backend --replicas=2
   ```
   Vérifier le retour de `API services` à **OK** au cycle suivant.

---

## 3. Plan B (secours pendant la soutenance)

En cas de souci matériel, réseau, lenteur Minikube ou manque de temps :

1. **Dossier de preuves hors-ligne (`docs/screenshots/`) :** préparer avant la soutenance des captures d'écran horodatées (et idéalement une courte vidéo de secours) couvrant :
   - un run GitHub Actions vert (`ci.yml` + package GHCR public) ;
   - `kubectl -n rdv get pods,svc,hpa` avec tous les pods `Ready` ;
   - le test `429` sur `/api/admin/login` + `/healthz` à `200` ;
   - l'application dans le navigateur + DevTools Console sans erreur CSP ;
   - `kubectl -n rdv get hpa -w` passant de `2` → `> 2` → `2` et le résumé k6 ;
   - Nagios vert → `API services` `CRITICAL` → retour à `OK`.
2. **Repli Docker Compose local (si Minikube plante) :**
   Lancer `backend/docker-compose.test.yml` pour montrer malgré tout l'architecture multi-instance (PostgreSQL + 2 réplicas API + Nginx sur `:18080` + frontend statique `nginx-unprivileged` sur `:8081`).
3. **Version courte (~7 min) si le jury raccourcit le créneau :**
   - Garder en direct : `kubectl get pods,hpa`, une réservation + consultation par code, et la bascule Nagios `scale 0 → 2`.
   - S'appuyer sur les captures `docs/screenshots/` pour la CI GHCR et la phase complète de descente HPA (5 min de cool-down).

---

## 4. Contrôles manuels à cocher (issus du plan DevOps)

À valider par un humain avant la soutenance finale (et à reporter dans [`docs/DEVOPS_PROGRESS.md`](../docs/DEVOPS_PROGRESS.md)) :

- [ ] **B2 — Déploiement vierge depuis le README :** sur un Minikube neuf, suivre uniquement [`devops/README.md`](README.md) (§2–§4) → tous les pods `Running` et `Ready`, PVC `rdv-postgres` en `Bound`.
- [ ] **B3 — Limitation de débit (429) :** 40 `POST` rapides sur `$BASE_URL/api/admin/login` retournent `429` en fin de rafale, tandis que `GET $BASE_URL/healthz` reste `200`.
- [ ] **B3 — En-têtes de sécurité et CSP dans le navigateur :** `curl -sI "$BASE_URL/"` affiche `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Content-Security-Policy` ; les polices Google Fonts et icônes Material Symbols chargent sans erreur CSP dans la console DevTools.
- [ ] **B4 — Autoscaling HPA sous charge k6 :** avec `metrics-server` actif, `k6 run devops/k6/load.js` fait passer `rdv-backend` de `2` à `> 2` réplicas (max `5`) autour de 50 % CPU, seuils k6 respectés, puis retour à `2` après le refroidissement (~5 min).
- [ ] **B5 — Supervision Nagios (OK → CRITICAL → OK) :** `sudo nagios4 -v /etc/nagios4/nagios.cfg` sans erreur, les 4 checks verts dans Nagios ; `kubectl -n rdv scale deploy/rdv-backend --replicas=0` fait passer `API services` en `CRITICAL`, puis `--replicas=2` le ramène à `OK` (captures enregistrées).
- [ ] **B6 — Image frontend statique, deep link et CI :** accès direct à `$BASE_URL/booking/lookup` répond `200` et charge la SPA ; parcours complet (consulter → réserver → consulter par code → annuler → admin `/admin/login`) fonctionnel via `rdv-nginx` ; pipeline `.github/workflows/ci.yml` vert sur GitHub Actions.
- [ ] **B7 — Durcissement non-root et PVC en cluster :** `rdv-postgres-0` démarre et monte son PVC en `uid/gid 70` + `fsGroup: 70` sans erreur de permission ; tout le trafic passe par le NodePort `30080`.
- [ ] **B8 — Répétition complète par un coéquipier :** un coéquipier n'ayant pas écrit les manifests déploie et exécute le scénario de ce fichier en suivant uniquement [`devops/README.md`](README.md) et `devops/DEMO.md`, puis archive les captures Plan B dans `docs/screenshots/`.
- [ ] **Pré-soutenance — Hygiène et registres :** vérifier qu'aucun secret réel n'est présent dans le dépôt et que les deux paquets GHCR (`rdv-backend`, `rdv-frontend`) sont en visibilité **Public**.
