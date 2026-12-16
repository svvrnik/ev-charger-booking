CREATE TABLE chargers(
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    location VARCHAR(100) NOT NULL
);

CREATE TABLE reservations(
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    charger_id BIGINT NOT NULL REFERENCES chargers(id),
    user_id VARCHAR(64) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT check_reservation_time CHECK (end_time > start_time),
    CONSTRAINT check_reservation_duration CHECK (end_time - start_time BETWEEN INTERVAL '1 hour' AND INTERVAL '6 hours'),
    CONSTRAINT check_reservation_status CHECK (status IN ('ACTIVE', 'CANCELLED'))
);