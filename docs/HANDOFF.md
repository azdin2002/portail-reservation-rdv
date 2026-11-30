# Hand-off backend → équipe Kubernetes / déploiement

## Image et runtime

- Image : `rdv-backend:<tag>` construite depuis `backend/Dockerfile` (multi-stage Maven/JDK 17 → JRE 17, utilisateur non-root, port **8080**, aucun secret dans l'image).
- Le procès est sans état en mémoire : les sessions Spring Session sont dans PostgreSQL (`spring_session`, Flyway V2).
- `SERVER_PORT` (défaut 8080) et `SPRING_PROFILES_ACTIVE=prod` (logs ECS structurés) sont attendus dans le Deployment.

## Probes

- Liveness : `GET /actuator/health/liveness`
- Readiness : `GET /actuator/health/readiness` (inclut le health indicator `db`)
- Global : `GET /actuator/health`
- Actuator n'expose que `health` et `info` ; Nginx ne publie pas ces chemins.
- Le backend est derrière un Service ClusterIP (pas de NodePort) ; Nginx est le seul point d'entrée `/api`.

## Variables d'environnement (ConfigMap / Secret)

ConfigMap non sensible : `DB_URL` (JDBC `...:5432/rdv`), `SERVER_PORT`, `SESSION_COOKIE_SECURE`, `DEMO_ENABLED`, `APP_ADMIN_BOOTSTRAP_USERNAME`.
Secret : `DB_USERNAME`, `DB_PASSWORD`, `DEMO_TOKEN` (en-tête `X-Demo-Token` du endpoint HPA), `APP_ADMIN_BOOTSTRAP_PASSWORD`.
Ne jamais mettre ces valeurs dans l'image ou dans Git. `SESSION_COOKIE_SECURE=true` derrière HTTPS ; `false` uniquement en local HTTP.

## Ressources et mise à l'échelle (points de départ à mesurer)

- replicas initiaux : 2 ; HPA min 2 / max 4, cible CPU 50 % (metrics-server requis).
- requests : `200m` CPU / `384Mi` mémoire ; limits : `500m` / `768Mi`.
- `rollingUpdate` : le vieux pod continue sur le nouveau schéma le temps du rollout ; Flyway verrouille le schéma au démarrage, donc prévoir expand-contract pour toute migration future.
- Le PVC PostgreSQL ne remplace pas une sauvegarde.

## Contrat et intégration Frontend

- Racine `/api`, même origine via Nginx : aucune configuration CORS côté backend.
- Dates `YYYY-MM-DD`, heures `HH:mm`, instants ISO-8601 ; code de confirmation affiché une seule fois (réponse de création), transmis ensuite dans le corps POST de lookup/cancel.
- Session cookie + `XSRF-TOKEN` : le Frontend appelle `GET /api/admin/me` au chargement (401 accepté, cookie posé) puis renvoie `X-XSRF-TOKEN` sur toutes les mutations admin, login compris.
- 429 reste la responsabilité de Nginx (`limit_req`) ; le backend ne limite pas le débit.
- Détail complet : `docs/spec/api-contract.md` et `openapi.yaml` à la racine.

## Vérification locale

Voir `docs/TEST_REPORT.md` : tests unitaires/intégration/concurrence, preuve deux instances derrière Nginx et résultats `docker build` / CI.
