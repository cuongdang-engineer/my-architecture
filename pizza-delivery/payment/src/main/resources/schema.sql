SELECT pg_advisory_lock(1);

CREATE TABLE IF NOT EXISTS payment (
    order_id     uuid        PRIMARY KEY,
    status       text        NOT NULL,
    amount_cents int         NOT NULL,
    updated_at   timestamptz NOT NULL
);

SELECT pg_advisory_unlock(1);
