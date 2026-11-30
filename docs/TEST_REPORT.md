# Backend test report

Generated for the RDV portal backend (Java 17 / Spring Boot 3.5.16 / PostgreSQL 16).

## Automated suite

`cd backend && ./mvnw -q verify` — **133 tests, 0 failures, 0 errors, 0 skipped** (Docker/Testcontainers available, Docker 29.1.3).

- Unit tests (Mockito + fixed Clock): booking creation rules, confirmation code generation/hashing, lookup/cancel rules, bootstrap, filter logic, configuration and architecture (ArchUnit).
- Integration tests (real PostgreSQL via Testcontainers): Flyway migrations, repository constraints (partial unique indexes, RESTRICT, CHECK), availability, booking concurrency (10 parallel HTTP requests × 20 iterations → exactly one 201 and nine 409 each time), full create → lookup → cancel → create-again journey, admin routes/security, actuator exposure and demo endpoint.
- Security tests: 401 without session, 403 wrong role/CSRF, session in `spring_session`, logout, BCrypt, no code/hash/password in responses or logs.

## Concurrency proof (single instance)

`BookingConcurrencyIT.shouldAcceptExactlyOneConcurrentBookingPerSlotAcrossTwentyRuns`: 10 requests released together for one slot, repeated 20 times, checked directly in PostgreSQL. Result: 1×201 + 9×409 `SLOT_ALREADY_BOOKED` per iteration, exactly one CONFIRMED row. Over the step-5 work a total of 80 iterations (4 full builds) were run without a failure.

## Multi-instance proof

See the generated section below (`backend/scripts/two-instances-check.sh`).

## Multi-replica proof (docker-compose.test.yml)
Generated 2026-11-30T20:37:59Z — Nginx round-robin over api1 + api2, shared PostgreSQL session.
Login through Nginx: HTTP 200
Create service: HTTP 201, id=1
Create slot: HTTP 201, id=1
GET /api/admin/me through Nginx 20x: 20/20 expected (HTTP 200), shared JDBC session
10 concurrent POST /api/bookings through Nginx: 1 x 201, 9 x 409
Full status distribution:       1 201       9 409 
PASS: two replicas, shared session, one active booking per slot.
