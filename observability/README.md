# observability

Metrics, logs and traces for the `lucky-draw` lab with Grafana, Loki, Tempo and Mimir. The app is not changed: the OpenTelemetry Java agent is attached when it starts.

## How data flows

| From | Signal | Through | To |
| --- | --- | --- | --- |
| App and load test (Java agent, OTLP) | metrics | Alloy | Mimir |
| App and load test (Java agent, OTLP) | logs | Alloy | Loki |
| App and load test (Java agent, OTLP) | traces | Alloy | Tempo |
| Postgres (scraped by Alloy) | metrics | Alloy | Mimir |
| Tempo (service graph, span metrics) | metrics | | Mimir |

## Requirements

- JDK 25
- Docker, running

## Run

Start the stack:

```bash
docker compose up -d
```

Start the app on port 8085. It also starts the lab database and creates `luckydraw_observability`, so the data of the other lab databases is not touched:

```bash
./scripts/run-app.sh
```

In another terminal, run the test case:

```bash
./scripts/run-test.sh
```

Open http://localhost:3002/d/lucky-draw. Reading needs no login; `admin` / `admin` can edit.

## Test case

100 spins per second for 60 seconds, then the invariant check. It passes when every spin is answered with `200` and N1 to N4 and F5 print `PASS`.

In Grafana, check that:

1. **Spins by status** shows `HTTP 200` rising to about 100 req/s.
2. A trace ID under **Recent spin traces** opens `lucky-draw-load-test` → `lucky-draw` → one span per SQL statement and `COMMIT`.
3. The log icon on the `lucky-draw` span shows the two request log lines of that trace.

## Alerts

Provisioned in `grafana/provisioning/alerting/rules.yaml`, shown under **Alerting**. No notification channel is configured.

| Alert | Fires when, for 30 seconds |
| --- | --- |
| Spin p99 above 200 ms | p99 latency is over the N5 limit |
| Spin 5xx ratio above 1% | more than 1% of spins return a server error |
| Sessions waiting on a lock | more than 5 database sessions wait on a lock |

## Configuration

| Variable | Default | Used by |
| --- | --- | --- |
| `APP_PORT` | `8085` | `run-app.sh`, `run-test.sh` |
| `LAB_DB_NAME` | `luckydraw_observability` | both scripts and `compose.yaml` |
| `LAB_DB_ADDRESS` | `host.docker.internal:5435` | `compose.yaml`, the database Alloy scrapes |
| `RATE` | `100` | `run-test.sh`, spins per second |
| `SECONDS_TO_RUN` | `60` | `run-test.sh` |
| `REQUEST_LOG_LEVEL` | `DEBUG` | `run-app.sh`. `INFO` turns the request log lines off |
| `GRAFANA_ADMIN_PASSWORD` | `admin` | `compose.yaml`, first start only |

Metrics are kept for 1 year (`mimir/mimir.yaml`), logs for 7 days (`loki/loki.yaml`), traces for 3 days (`tempo/tempo.yaml`). All are on local Docker volumes.

## Limits

- Every request is traced and logged. This costs CPU and memory, so do not compare results with `lucky-draw/TEST-RESULTS.md`. For high rates, set `REQUEST_LOG_LEVEL=INFO` and `OTEL_TRACES_SAMPLER=parentbased_traceidratio`, `OTEL_TRACES_SAMPLER_ARG=0.1` for both scripts.
- Lock waits are sampled every 5 seconds, so short ones are missed.
- Ports are bound to `127.0.0.1` and Grafana allows anonymous access. This is for a local lab only.

## Stop

Stop the app with Ctrl+C, then:

```bash
docker compose down
```

Add `-v` to delete the stored metrics, logs and traces.
