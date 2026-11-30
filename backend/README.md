# Backend — Portail de réservation de rendez-vous

API REST Java 17 / Spring Boot 3.5.16, PostgreSQL 16 et Flyway.

## Prérequis

- JDK 17, Docker (pour les tests d'intégration avec Testcontainers), Maven Wrapper inclus (`./mvnw`).

## Configuration

Toutes les valeurs sensibles viennent de l'environnement. Copier `.env.example` dans ce
dossier en `.env` (ignoré par Git) et remplacer les emplacements `<...>` avant de démarrer,
puis `set -a; source .env; set +a` avant `./mvnw spring-boot:run` (Spring Boot lit les
variables du processus, pas directement le fichier `.env`).

| Variable | Rôle | Défaut |
|---|---|---|
| `DB_HOST_PORT` | Port hôte publié par `docker-compose.dev.yml` | `5432` |
| `DB_URL` | JDBC PostgreSQL (doit utiliser le même port hôte) | — (obligatoire) |
| `DB_USERNAME` / `DB_PASSWORD` | Identifiants PostgreSQL | — (obligatoires) |
| `SESSION_COOKIE_SECURE` | Cookie de session sécurisé (HTTPS) | `true` |
| `DEMO_ENABLED` | Active `GET /api/demo/cpu` | `false` |
| `DEMO_TOKEN` | Valeur attendue de l'en-tête `X-Demo-Token` | — (vide) |
| `APP_ADMIN_BOOTSTRAP_USERNAME` / `APP_ADMIN_BOOTSTRAP_PASSWORD` | Premier compte admin, créé seulement si la table est vide et les deux variables sont présentes | — (aucun) |
| `SERVER_PORT` | Port HTTP | `8080` |

Endpoints d'exploitation : `/actuator/health`, `/actuator/health/liveness` et
`/actuator/health/readiness` (readiness inclut la base). Les autres endpoints Actuator
ne sont pas exposés et ne sont pas publiés par Nginx. Le profil `prod` active les logs
console structurés (ECS).

Le profil `local` fournit des valeurs PostgreSQL par défaut, désactive le cookie sécurisé
et active Swagger UI. Swagger UI reste désactivé dans le profil par défaut.

## Construire et tester

```bash
cd backend
./mvnw -q verify
./mvnw -q -DskipTests package
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Le schéma appartient à Flyway (`src/main/resources/db/migration`) avec
`spring.jpa.hibernate.ddl-auto=validate` ; les sessions JDBC sont gérées par Spring Session
sans création de schéma par l'application.

_Ce README est un socle : la documentation complète (migrations, admin, environnements) sera
finalisée à l'étape 10._
