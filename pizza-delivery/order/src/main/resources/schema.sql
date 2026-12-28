SELECT pg_advisory_lock(1);

CREATE TABLE IF NOT EXISTS orders (
    order_id         uuid   PRIMARY KEY,
    order_number     bigint GENERATED ALWAYS AS IDENTITY (START WITH 1001) UNIQUE,
    request_id       uuid   NOT NULL UNIQUE,
    delivery_address text   NOT NULL,
    total_cents      int    NOT NULL CHECK (total_cents >= 0)
);

CREATE TABLE IF NOT EXISTS order_item (
    order_id         uuid NOT NULL REFERENCES orders (order_id),
    line_number      int  NOT NULL,
    product_code     text NOT NULL,
    name             text NOT NULL,
    quantity         int  NOT NULL CHECK (quantity > 0),
    unit_price_cents int  NOT NULL CHECK (unit_price_cents >= 0),
    PRIMARY KEY (order_id, line_number)
);

CREATE TABLE IF NOT EXISTS order_timeline (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id    uuid        NOT NULL REFERENCES orders (order_id),
    event_type  text        NOT NULL,
    occurred_at timestamptz NOT NULL,
    reason      text,
    UNIQUE (order_id, event_type)
);

SELECT pg_advisory_unlock(1);
