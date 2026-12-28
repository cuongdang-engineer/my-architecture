# lucky-draw

Lab for a prize wheel under load. This is level D1: one Postgres transaction per spin. The design is in the knowledge hub page `01-lucky-draw-design`.

## Requirements

- JDK 25
- Docker, running

## Run

```bash
docker compose up -d
```

```bash
./gradlew :lucky-draw-api:bootRun
```

Open http://localhost:8080/?player=player-1. Players are `player-1` to `player-100000`.

The API contract is in [`../api-contracts`](../api-contracts/README.md).

## Test

```bash
./gradlew build
```

## Lab dashboard

```bash
docker compose up -d
```

```bash
./gradlew :lab-dashboard:bootRun
```

Open http://localhost:8087. Pick a scenario and press Run. The dashboard starts its own app instances on ports 8101 and up, on the database `luckydraw_lab`, warms them up, resets the data, sends the load and checks the invariants. The data of the app on port 8080 is not touched. One scenario runs at a time, and it shares the machine with everything else that is running.

Each finished run is stored as a JSON file in `results/`. A run that fails to start or is interrupted is not stored.

Scenarios, the level name stored with each run (`lab.level`), ports and warm-up are in `lab-dashboard/src/main/resources/application.yml`.

| Expectation | A run passes when the invariants hold and |
| --- | --- |
| `ALL_ANSWERED` | every spin is answered, and p99 is within the limit if one is set |
| `FAST_REJECTION` | every spin that is not answered gets a `503` |
| `CRASH_SAFE` | at least one spin is answered |
| `MEASURE` | at least one spin is answered |

The latest scenario results and what they mean are in [TEST-RESULTS.md](TEST-RESULTS.md).

## Lab tools

The load generator sends at a fixed rate and does not wait for answers. Latency counts from the time a spin was due.

```bash
./gradlew :lab-tools:loadTest --args="rate=700 seconds=20"
```

| Argument | Default | Meaning |
| --- | --- | --- |
| `url` | `http://localhost:8080` | One URL, or several separated by commas |
| `rate` | `200` | Spins per second |
| `seconds` | `30` | How long to send |
| `players` | `100000` | Players to pick from |
| `copies` | `1` | Times each request ID is sent at once |

The checker verifies N1 to N4 and the per player limit. N4 uses the request IDs that the last load test saw answered, in `build/answered-requests.txt`.

```bash
./gradlew :lab-tools:verifyInvariants
```

## Reset

The campaign is loaded once, into an empty database. Start again after changing it:

```bash
docker compose down -v
```

## Resource limits

| What | CPU | Memory | Set in |
| --- | --- | --- | --- |
| Postgres | 2 | 2 GiB | `compose.yaml`, a hard limit |
| Each app instance | 2 | 2 GiB, 1.5 GiB of it heap | `lab.instance-jvm-options` and `bootRun` |

The app runs outside Docker, so its values are JVM settings and not a hard limit. The JVM sizes its threads and heap for them, but the process can still use a little more. Running the jar with `java -jar` applies no limit. The load generator has none.

## Configuration

| Variable | Default | Meaning |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | the `compose.yaml` database | |
| `DB_POOL_SIZE` | `10` | Connections per instance |
| `CAMPAIGN_STARTS_AT` | `2026-01-01T00:00:00Z` | Spins before this time are rejected |
| `CAMPAIGN_PLAYERS` | `100000` | Players created with the campaign |
| `API_DOCS_ORIGIN` | `http://localhost:8088` | Origin allowed to call the API from Swagger UI |

`lucky-draw.history-size` (20) is the number of spins returned for a player. Prizes, stock, odds and limits are under `lucky-draw.campaign` in `application.yml`.

## D1 results

2026-12-28, before the resource limits above. App, load generator and Postgres on one machine, Docker with 5 CPUs, 10 connections per instance, 20 seconds per run, one run each.

| Instances | Offered per second | Answered per second | p99 |
| --- | --- | --- | --- |
| 1 | 700 | 700 | 40 ms |
| 2 | 700 | 700 | 25 ms |
| 4 | 700 | 700 | 49 ms |
| 1 | 1500 | 911 | 8.9 s |
| 2 | 1500 | 697 | 9.9 s |
| 4 | 1500 | 493 | 9.9 s |

- **The row everyone waits for is the `VOUCHER_20K` stock row** (60% of spins). Under load, `pg_stat_activity` shows sessions in `Lock` on `UPDATE prize`: 5 with 1 instance, 14 with 2, 37 with 4.
- More instances add waiting sessions and lower the throughput.
- After `kill -9` under load, all 2433 answered spins were stored and N1 to N4 passed.
- Overload is not rejected early (N9): spins time out and connections are refused instead of a fast `503`.
