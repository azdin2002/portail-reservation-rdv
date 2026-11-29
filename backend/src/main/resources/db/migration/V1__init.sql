CREATE TABLE service (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(255),
  timezone VARCHAR(64) NOT NULL DEFAULT 'Africa/Casablanca',
  active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE slot (
  id BIGSERIAL PRIMARY KEY,
  service_id BIGINT NOT NULL REFERENCES service(id) ON DELETE RESTRICT,
  slot_date DATE NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CHECK (end_time > start_time)
);

CREATE UNIQUE INDEX uq_slot_active_start
ON slot(service_id, slot_date, start_time) WHERE active;

CREATE INDEX ix_slot_lookup ON slot(service_id, slot_date, active);

CREATE TABLE booking (
  id BIGSERIAL PRIMARY KEY,
  slot_id BIGINT NOT NULL REFERENCES slot(id) ON DELETE RESTRICT,
  client_name VARCHAR(100) NOT NULL,
  client_email VARCHAR(254) NOT NULL,
  confirmation_code_hash VARCHAR(64) NOT NULL UNIQUE,
  status VARCHAR(12) NOT NULL CHECK (status IN ('CONFIRMED','CANCELLED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  cancelled_at TIMESTAMPTZ,
  CHECK (
    (status = 'CONFIRMED' AND cancelled_at IS NULL)
    OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL)
  )
);

CREATE UNIQUE INDEX uq_booking_active_slot
ON booking(slot_id) WHERE status = 'CONFIRMED';

CREATE INDEX ix_booking_slot ON booking(slot_id);

CREATE TABLE admin_user (
  id BIGSERIAL PRIMARY KEY,
  username VARCHAR(80) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);
