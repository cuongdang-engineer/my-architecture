SELECT pg_advisory_lock(1);

CREATE TABLE IF NOT EXISTS ticket (
    order_id           uuid        PRIMARY KEY,
    order_number       bigint      NOT NULL,
    items              jsonb       NOT NULL,
    simulate_rejection boolean     NOT NULL,
    status             text        NOT NULL,
    next_step_at       timestamptz,
    updated_at         timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS ticket_next_step_at_index ON ticket (next_step_at) WHERE next_step_at IS NOT NULL;

SELECT pg_advisory_unlock(1);
