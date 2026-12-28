SELECT pg_advisory_lock(1);

CREATE TABLE IF NOT EXISTS delivery (
    order_id         uuid        PRIMARY KEY,
    order_number     bigint      NOT NULL,
    address          text        NOT NULL,
    simulate_absence boolean     NOT NULL,
    status           text        NOT NULL,
    next_step_at     timestamptz,
    updated_at       timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS delivery_next_step_at_index ON delivery (next_step_at) WHERE next_step_at IS NOT NULL;

SELECT pg_advisory_unlock(1);
