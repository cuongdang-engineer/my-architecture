CREATE TABLE IF NOT EXISTS orders (
    id         uuid PRIMARY KEY,
    product_id text NOT NULL,
    quantity   integer NOT NULL
);
