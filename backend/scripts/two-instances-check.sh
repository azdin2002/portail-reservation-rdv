#!/usr/bin/env bash
# Proof that two API replicas behind Nginx share the JDBC session and still
# allow exactly one booking per slot. Requires env vars for admin bootstrap.
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME=rdv-test
BASE=http://localhost:18080
REPORT=../docs/TEST_REPORT.md
ADMIN_USER=${APP_ADMIN_BOOTSTRAP_USERNAME:?admin username required}
ADMIN_PASS=${APP_ADMIN_BOOTSTRAP_PASSWORD:?admin password required}
DB_PASS=${DB_PASSWORD:?database password required}
JAR=$(mktemp)
TMP=$(mktemp -d)
cleanup() {
  rm -f "$JAR"; rm -rf "$TMP"
  if [ "${KEEP:-0}" != "1" ]; then
    docker compose -f docker-compose.test.yml down >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

log() { echo "$@" | tee -a "$REPORT"; }

log ""
log "## Multi-replica proof (docker-compose.test.yml)"
log "Generated $(date -u +%Y-%m-%dT%H:%M:%SZ) — Nginx round-robin over api1 + api2, shared PostgreSQL session."

DB_USERNAME=rdv DB_PASSWORD="$DB_PASS" \
APP_ADMIN_BOOTSTRAP_USERNAME="$ADMIN_USER" APP_ADMIN_BOOTSTRAP_PASSWORD="$ADMIN_PASS" \
docker compose -f docker-compose.test.yml up -d --build >/dev/null

for _ in $(seq 1 60); do
  if curl -sf "$BASE/actuator/health" >/dev/null 2>&1; then break; fi
  sleep 2
done
curl -sf "$BASE/actuator/health" >/dev/null

# First request only sets the XSRF-TOKEN cookie (401 from /me is expected).
curl -sS -c "$JAR" "$BASE/api/admin/me" >/dev/null || true
token() { awk '$6=="XSRF-TOKEN" {print $7}' "$JAR" | tail -1; }
T=$(token)
[ -n "$T" ] || { log "FAIL: no XSRF-TOKEN cookie"; exit 1; }

LOGIN_STATUS=$(curl -sS -b "$JAR" -c "$JAR" -o "$TMP/login.json" -w '%{http_code}' \
  -X POST "$BASE/api/admin/login" -H 'Content-Type: application/json' \
  -H "X-XSRF-TOKEN: $T" \
  -d "{\"username\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}")
log "Login through Nginx: HTTP $LOGIN_STATUS"
[ "$LOGIN_STATUS" = "200" ] || { log "FAIL: login did not return 200"; exit 1; }

NAME="it-multi-$(date +%s)"
SERVICE_STATUS=$(curl -sS -b "$JAR" -c "$JAR" -o "$TMP/service.json" -w '%{http_code}' \
  -X POST "$BASE/api/admin/services" -H 'Content-Type: application/json' \
  -H "X-XSRF-TOKEN: $(token)" \
  -d "{\"name\":\"$NAME\",\"description\":\"multi-replica proof\",\"timezone\":\"Africa/Casablanca\"}")
[ "$SERVICE_STATUS" = "201" ] || { log "FAIL: service creation returned HTTP $SERVICE_STATUS"; exit 1; }
SERVICE_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$TMP/service.json")
log "Create service: HTTP $SERVICE_STATUS, id=$SERVICE_ID"

DAY=$(date -d '+30 days' +%F)
SLOT_STATUS=$(curl -sS -b "$JAR" -c "$JAR" -o "$TMP/slot.json" -w '%{http_code}' \
  -X POST "$BASE/api/admin/slots" -H 'Content-Type: application/json' \
  -H "X-XSRF-TOKEN: $(token)" \
  -d "{\"serviceId\":$SERVICE_ID,\"date\":\"$DAY\",\"startTime\":\"09:00\",\"endTime\":\"09:30\"}")
[ "$SLOT_STATUS" = "201" ] || { log "FAIL: slot creation returned HTTP $SLOT_STATUS"; exit 1; }
SLOT_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$TMP/slot.json")
log "Create slot: HTTP $SLOT_STATUS, id=$SLOT_ID"

OK=0
for _ in $(seq 1 20); do
  STATUS=$(curl -sS -b "$JAR" -c "$JAR" -o /dev/null -w '%{http_code}' "$BASE/api/admin/me")
  [ "$STATUS" = "200" ] && OK=$((OK + 1))
done
log "GET /api/admin/me through Nginx 20x: $OK/20 expected (HTTP 200), shared JDBC session"
[ "$OK" = "20" ] || { log "FAIL: session not shared across replicas"; exit 1; }

seq 1 10 | xargs -P 10 -I{} curl -sS -o /dev/null -w '%{http_code}\n' \
  -X POST "$BASE/api/bookings" -H 'Content-Type: application/json' \
  -d "{\"slotId\":$SLOT_ID,\"name\":\"Alice\",\"email\":\"alice@example.com\"}" \
  > "$TMP/codes.txt"
CREATED=$(grep -c '^201$' "$TMP/codes.txt" || true)
CONFLICTS=$(grep -c '^409$' "$TMP/codes.txt" || true)
log "10 concurrent POST /api/bookings through Nginx: $CREATED x 201, $CONFLICTS x 409"
log "Full status distribution: $(sort "$TMP/codes.txt" | uniq -c | tr '\n' ' ')"
[ "$CREATED" = "1" ] && [ "$CONFLICTS" = "9" ] || { log "FAIL: expected exactly 1x201 and 9x409"; exit 1; }
log "PASS: two replicas, shared session, one active booking per slot."
