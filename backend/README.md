# Backend — Portail de réservation de rendez-vous

API REST Java 17 / Spring Boot 3.5.16, PostgreSQL 16 et Flyway.

## Prérequis

- JDK 17, Docker (pour les tests d'intégration avec Testcontainers), Maven Wrapper inclus (`./mvnw`).

## Configuration

Toutes les valeurs sensibles viennent de l'environnement. Copier `.env.example` à la racine
en `.env` (ignoré par Git) et remplacer les emplacements `<...>` avant de démarrer.
Voir `.env.example` pour la liste complète : `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
`SESSION_COOKIE_SECURE`, `DEMO_ENABLED`, `DEMO_TOKEN`, `APP_ADMIN_BOOTSTRAP_USERNAME`,
`APP_ADMIN_BOOTSTRAP_PASSWORD`, `SERVER_PORT`.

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
