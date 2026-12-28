CREATE TABLE IF NOT EXISTS stock (
    product_id text PRIMARY KEY,
    available  integer NOT NULL
);

CREATE TABLE IF NOT EXISTS reservation (
    order_id uuid PRIMARY KEY
);
