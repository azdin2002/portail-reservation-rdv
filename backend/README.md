# Backend — Portail de réservation de rendez-vous

API REST Java 17 / Spring Boot 3.5.16, PostgreSQL 16 et Flyway.

## Prérequis

- JDK 17, Docker (tests Testcontainers et composes de test), Python 3 (script de preuve multi-réplicas), Maven Wrapper inclus (`./mvnw`).
- PostgreSQL 16 via `docker compose -f docker-compose.dev.yml up -d db` (port hôte `${DB_HOST_PORT:-5432}`).

## Lancement

Les secrets et réglages viennent de l'environnement du processus : Spring Boot ne lit pas
directement `.env`. Copier `.env.example` dans ce dossier en `.env` (ignoré par Git), remplacer
les emplacements `<...>`, puis :

```bash
set -a; source .env; set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Le profil `local` fournit des valeurs PostgreSQL par défaut, désactive le cookie sécurisé,
active Swagger UI et insère deux services avec des créneaux futurs (`LocalDataSeeder`).
Le profil par défaut garde Swagger UI désactivé et n'insère aucune donnée.

## Run with Docker only

No JDK or Maven needed on the host — everything runs in containers (`rdv-docker` project,
its own volume `rdv-docker-pgdata`). In `backend/.env`, set `DB_USERNAME`, `DB_PASSWORD`,
`SESSION_COOKIE_SECURE=false` (plain HTTP), `DEMO_ENABLED` and `DEMO_TOKEN`. Missing
variables make Compose fail with an explicit message. The API is published on
`API_HOST_PORT` (default `8080`): if another project already uses 8080, set
`API_HOST_PORT=18080` in `.env` (or export it for one command) and use that port below.

```bash
cd backend
./run.sh docker                                              # shortcut for the up command below
docker compose -f docker-compose.yml --env-file .env up -d --build
docker compose -f docker-compose.yml logs -f                 # follow db + api logs
curl http://localhost:8080/actuator/health                   # expect {"status":"UP",...}; use API_HOST_PORT if changed
docker compose -f docker-compose.yml down                    # stop, keep the database volume
```

## Configuration

| Variable | Rôle | Défaut |
|---|---|---|
| `DB_HOST_PORT` | Port hôte publié par `docker-compose.dev.yml` | `5432` |
| `API_HOST_PORT` | Port hôte publié par `docker-compose.yml` (API) | `8080` |
| `DB_URL` | JDBC PostgreSQL (doit utiliser le même port hôte) | — (obligatoire) |
| `DB_USERNAME` / `DB_PASSWORD` | Identifiants PostgreSQL | — (obligatoires) |
| `SESSION_COOKIE_SECURE` | Cookie de session sécurisé (HTTPS) | `true` |
| `DEMO_ENABLED` | Active `GET /api/demo/cpu` | `false` |
| `DEMO_TOKEN` | Valeur attendue de l'en-tête `X-Demo-Token` | — (vide) |
| `APP_ADMIN_BOOTSTRAP_USERNAME` / `APP_ADMIN_BOOTSTRAP_PASSWORD` | Premier compte admin | — (aucun) |
| `SERVER_PORT` | Port HTTP | `8080` |

Endpoints d'exploitation : `/actuator/health`, `/actuator/health/liveness`,
`/actuator/health/readiness` (readiness inclut la base). Les autres endpoints Actuator
ne sont pas exposés et ne sont pas publiés par Nginx. Le profil `prod` active les logs
console structurés (ECS).

## Migrations

Le schéma appartient exclusivement à Flyway (`src/main/resources/db/migration`, V1 = schéma
métier, V2 = tables Spring Session). `spring.jpa.hibernate.ddl-auto=validate` et
`spring.session.jdbc.initialize-schema=never`. Ne jamais modifier une migration appliquée :
ajouter `V<n>__*.sql`. Ne pas éditer les SQL sous `database/` (référence d'un autre membre).

## Tests

```bash
./mvnw -q verify                  # unitaires + Testcontainers (Docker requis)
./mvnw -q -DskipTests package
scripts/two-instances-check.sh    # preuve multi-réplicas (voir docs/TEST_REPORT.md)
```

La collection `requests.http` couvre toutes les routes du contrat. Les preuves de
concurrence et la liste des tests sont dans `docs/TEST_REPORT.md`.

## Administrateur initial

Définir les deux variables `APP_ADMIN_BOOTSTRAP_USERNAME` et
`APP_ADMIN_BOOTSTRAP_PASSWORD` avant le premier démarrage. `AdminBootstrap` crée alors
**un seul** compte (mot de passe hashé BCrypt) et ne fait rien si la table `admin_user`
contient déjà un compte ou si l'une des variables manque. Le mot de passe n'est jamais loggé.
Le nom d'utilisateur doit contenir **3 à 80 caractères** et le mot de passe **au plus 255**,
sinon l'application refuse de démarrer (un compte hors bornes ne pourrait jamais se
connecter, et l'amorçage ne s'exécute qu'une fois).
Pour ajouter un autre administrateur, utiliser la procédure convenue avec l'équipe (aucun
secret codé en dur dans le code).

## Livraison

`Dockerfile` multi-stage (Maven/JDK 17 puis JRE 17, utilisateur non-root, port 8080),
`.dockerignore`, `.github/workflows/ci.yml` et notes pour l'équipe Kubernetes dans
`docs/HANDOFF.md`. Sur `main`, la CI publie l'image sur GHCR (`ghcr.io/azdin2002/rdv-backend`)
avec les tags `sha-<40 hex>` et `latest`.
