SELECT pg_advisory_lock(1);

CREATE TABLE IF NOT EXISTS campaign (
    id        int         PRIMARY KEY CHECK (id = 1),
    name      text        NOT NULL,
    starts_at timestamptz NOT NULL
);

CREATE TABLE IF NOT EXISTS prize (
    code           text PRIMARY KEY,
    name           text NOT NULL,
    tier           int  NOT NULL UNIQUE,
    stock          int  NOT NULL CHECK (stock >= 0),
    remaining      int  NOT NULL CHECK (remaining >= 0),
    odds_per_mille int  NOT NULL CHECK (odds_per_mille >= 0),
    max_per_player int
);

CREATE TABLE IF NOT EXISTS player (
    id             text PRIMARY KEY,
    starting_spins int  NOT NULL,
    balance        int  NOT NULL CHECK (balance >= 0)
);

CREATE TABLE IF NOT EXISTS spin (
    id            bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_id    uuid        NOT NULL UNIQUE,
    player_id     text        NOT NULL REFERENCES player (id),
    prize_code    text        REFERENCES prize (code),
    balance_after int         NOT NULL,
    created_at    timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS spin_player_id_index ON spin (player_id, id DESC);

SELECT pg_advisory_unlock(1);
