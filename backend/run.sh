#!/usr/bin/env bash
# One-command local start for the RDV backend (WSL / Linux / macOS).
#   ./run.sh          start database + backend (profile local)
#   ./run.sh docker   start PostgreSQL + API containers from docker-compose.yml
#   ./run.sh stop     stop the database (data is kept)
#   ./run.sh test     run all tests (needs Docker)
#   ./run.sh reset    stop the database AND delete its data (asks first)
set -euo pipefail
cd "$(dirname "$0")"
die() { echo "ERROR: $*" >&2; exit 1; }
COMPOSE=(docker compose -f docker-compose.dev.yml)

# ---- 0. Docker-only mode (no Java/Maven needed on the host) ---------------
case "${1:-}" in
  docker)
    if [ -f .env ]; then ENV_FILE=.env
    elif [ -f ../.env ]; then ENV_FILE=../.env
    elif [ -f .env.example ]; then
      cp .env.example .env
      die "Created backend/.env from .env.example. Set DB_USERNAME, DB_PASSWORD, SESSION_COOKIE_SECURE=false, DEMO_ENABLED and DEMO_TOKEN, then run ./run.sh docker again."
    else
      die "No .env or .env.example found in backend/."
    fi
    docker info >/dev/null 2>&1 || die "Docker is not running (start Docker Desktop and enable WSL integration)."
    # shellcheck disable=SC1090
    set -a; . <(tr -d '\r' < "$ENV_FILE"); set +a
    API_PORT="${API_HOST_PORT:-8080}"
    if command -v ss >/dev/null && ss -ltn 2>/dev/null | grep -q ":${API_PORT} "; then
      die "Port $API_PORT is already used. Set API_HOST_PORT to a free port in $ENV_FILE, then retry."
    fi
    echo "Starting PostgreSQL + API (project rdv-docker) on http://localhost:$API_PORT"
    exec docker compose -f docker-compose.yml --env-file "$ENV_FILE" up -d --build
    ;;
esac

# ---- 1. Java 17 (the default java may be 11) ------------------------------
java_major() {
  "$1/bin/java" -version 2>&1 | awk -F'"' '/version/ { split($2, a, "."); print (a[1] == "1") ? a[2] : a[1]; exit }'
}
JDK=""
for c in "${JAVA_HOME:-}" "$HOME/tools/jdk-17" /usr/lib/jvm/*17* /usr/lib/jvm/*jdk-17*; do
  [ -n "$c" ] && [ -x "$c/bin/java" ] || continue
  if [ "$(java_major "$c" 2>/dev/null || true)" = "17" ]; then JDK="$c"; break; fi
done
[ -n "$JDK" ] || die "Java 17 not found. Install it (sudo apt install openjdk-17-jdk) or set JAVA_HOME to a JDK 17."
export JAVA_HOME="$JDK" PATH="$JDK/bin:$PATH"

# ---- 2. Environment file --------------------------------------------------
ENV_FILE=""
for f in .env ../.env; do [ -f "$f" ] && { ENV_FILE="$f"; break; }; done
if [ -z "$ENV_FILE" ]; then
  [ -f .env.example ] || die "No .env and no .env.example in backend/."
  cp .env.example .env
  die "Created backend/.env from .env.example. Open it, set DB_PASSWORD (and check DB_URL / DB_USERNAME), then run ./run.sh again."
fi
# strip Windows line endings, then export every variable of the file
set -a; . <(tr -d '\r' < "$ENV_FILE"); set +a
for v in DB_URL DB_USERNAME DB_PASSWORD; do
  [ -n "${!v:-}" ] || die "$v is empty or missing in $ENV_FILE (compare with .env.example)."
done

# ---- 3. Docker ------------------------------------------------------------
docker info >/dev/null 2>&1 || die "Docker is not running (start Docker Desktop and enable WSL integration)."

case "${1:-start}" in
  start)
    if command -v ss >/dev/null && ss -ltn 2>/dev/null | grep -q ':18080 '; then
      die "Port 18080 is already used (another backend still running?). Stop it, then retry."
    fi
    echo "Java: $JAVA_HOME"
    echo "Starting PostgreSQL..."
    "${COMPOSE[@]}" --env-file "$ENV_FILE" up -d --wait db
    echo "Starting backend on http://localhost:18080 (Ctrl+C to stop)"
    exec ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
    ;;
  stop)
    "${COMPOSE[@]}" --env-file "$ENV_FILE" stop db
    ;;
  test)
    exec ./mvnw verify
    ;;
  reset)
    read -r -p "This deletes ALL local database data. Type yes to continue: " a
    [ "$a" = "yes" ] || die "Cancelled."
    "${COMPOSE[@]}" --env-file "$ENV_FILE" down -v
    ;;
  *) die "Unknown command '$1'. Use: start | docker | stop | test | reset" ;;
esac
