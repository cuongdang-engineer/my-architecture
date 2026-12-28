# my-architecture

Architecture labs. The main one is `lucky-draw`, a prize wheel under load on one Spring Boot app and one Postgres, with observability, an end-to-end API test and a non-functional test (NFT) around it. `pizza-delivery` is a separate lab, a saga across four services on Kafka.

## Folders

| Folder | What it is | Details |
| --- | --- | --- |
| `lucky-draw` | The app (`lucky-draw-api`), the load generator and invariant checker (`lab-tools`), the lab dashboard (`lab-dashboard`) | [README](lucky-draw/README.md), [test results](lucky-draw/TEST-RESULTS.md) |
| `observability` | Grafana, Loki, Tempo, Mimir and Alloy, plus scripts that run the app with the OpenTelemetry Java agent | [README](observability/README.md) |
| `e2e-api-test` | End-to-end API test in Python | [README](e2e-api-test/README.md) |
| `nft-test` | k6 load test and its Grafana dashboard | [README](nft-test/README.md) |
| `api-contracts` | OpenAPI contracts in Swagger UI | [README](api-contracts/README.md) |
| `pizza-delivery` | Pizza orders as a choreographed saga: four Spring Boot services, Kafka and Postgres, not part of the flows below | [README](pizza-delivery/README.md) |
| `spring-microservices-template` | Template for new Spring Boot labs, not part of the flows below | [README](spring-microservices-template/README.md) |

## Components

```mermaid
flowchart LR
    browser["Browser"]
    e2e["e2e-api-test<br/>run_e2e.py"]
    k6["nft-test<br/>k6 container"]
    load["lab-tools<br/>load test"]
    swagger["Swagger UI<br/>:8088"]
    dashboard["lab-dashboard<br/>:8087"]

    subgraph app["lucky-draw app :8085 (:8080 with bootRun)"]
        controller["CampaignController<br/>PlayerController"]
        service["CampaignService<br/>PlayerService<br/>SpinService"]
        repository["Campaign, Player,<br/>Prize, Spin repositories"]
        controller --> service --> repository
    end

    instances["App instances<br/>:8101 and up"]
    postgres[("Postgres :5435<br/>one database per use")]

    browser -->|"wheel page and API"| controller
    browser -->|"contracts"| swagger
    browser -->|"Try it out, :8080"| controller
    browser -->|"pick a scenario, Try it out"| dashboard
    e2e -->|"GET and POST /players"| controller
    k6 -->|"POST spins"| controller
    load -->|"POST spins"| controller
    dashboard -->|"starts and loads"| instances
    repository -->|"JDBC"| postgres
    instances -->|"JDBC, luckydraw_lab"| postgres
    dashboard -->|"reset and check"| postgres
```

| API | Does |
| --- | --- |
| `GET /campaign` | Campaign name, start time, server time and prizes |
| `GET /players/{playerId}` | Spins left and the latest 20 spins |
| `POST /players/{playerId}/spins` | One spin, in one database transaction. The `requestId` in the body makes a retry safe |

| Database | Used by |
| --- | --- |
| `luckydraw` | `bootRun` on port 8080 |
| `luckydraw_observability` | `observability/scripts/run-app.sh` on port 8085, so also the e2e test and the NFT |
| `luckydraw_lab` | Instances started by the lab dashboard |

## Observability

The app code is not changed. `run-app.sh` attaches the OpenTelemetry Java agent, and `run-test.sh` attaches it to the load test too.

```mermaid
flowchart LR
    loadtest["lab-tools load test<br/>+ Java agent"]
    app["lucky-draw :8085<br/>+ Java agent"]
    postgres[("Postgres :5435")]
    k6["k6"]

    subgraph stack["observability (Docker Compose)"]
        alloy["Alloy<br/>:4317, :4318, UI :12345"]
        mimir["Mimir<br/>:9009"]
        loki["Loki<br/>:3100"]
        tempo["Tempo<br/>:3200, OTLP :4318"]
        grafana["Grafana<br/>:3002 on the host"]
    end

    loadtest -->|"HTTP"| app
    app -->|"JDBC"| postgres
    loadtest -->|"OTLP metrics, logs, traces :4318"| alloy
    app -->|"OTLP metrics, logs, traces :4318"| alloy
    alloy -->|"scrapes every 5s"| postgres
    alloy -->|"metrics"| mimir
    alloy -->|"logs"| loki
    alloy -->|"traces"| tempo
    tempo -->|"service graph and span metrics"| mimir
    k6 -->|"remote write"| mimir
    grafana -->|"queries metrics"| mimir
    grafana -->|"queries logs"| loki
    grafana -->|"queries traces"| tempo
```

| Signal | From | Stored in | Kept | Seen in Grafana |
| --- | --- | --- | --- | --- |
| Metrics | Java agent, Postgres, Tempo, k6 | Mimir | 1 year | [Lucky Draw dashboard](http://localhost:3002/d/lucky-draw), [NFT results](http://localhost:3002/d/nft-results), alerts |
| Logs | Java agent | Loki | 7 days | Application logs panel, log link on a span |
| Traces | Java agent | Tempo | 3 days | Recent spin traces panel, Explore |

The Postgres metrics include `lab_lock_wait_sessions`, the number of sessions waiting on a lock. Alerts on p99, 5xx ratio and lock waits are listed in [observability/README.md](observability/README.md#alerts).

## E2E API test

`e2e-api-test/run_e2e.py` calls the app on port 8085 and checks the status and body of every call. Its 5 test cases run one after another. A failed step skips the rest of its case only.

- Results: `PASS`, `FAIL` or `SKIP` lines in the terminal, and an HTML report in `e2e-api-test/reports/latest.html` with failed steps in red.
- Trace: the calls of one test case send the same trace ID, so each case is one trace in Tempo. The report links to it.

```mermaid
sequenceDiagram
    autonumber
    participant T as run_e2e.py
    participant A as lucky-draw :8085
    participant D as Postgres :5435
    participant O as Alloy and Tempo

    loop each case, until its players have 20 spins
        T->>A: GET /players/{id}
        A->>D: read balance and history
        A-->>T: 200
    end

    T->>A: GET /players/{id}
    A-->>T: 200, 20 spins left

    T->>A: POST /players/{id}/spins with a new requestId
    A->>D: read the campaign start time
    A->>D: lock the player row (FOR UPDATE)
    A->>D: look up the requestId
    A->>D: read prizes, take one from stock if won
    A->>D: update the balance, insert the spin, COMMIT
    A-->>T: 200, 19 spins left

    T->>A: GET /players/{id}
    A-->>T: 200, the spin is first in the history

    T->>A: POST the same requestId again
    A-->>T: 200, same spinId, 19 spins left

    T->>A: POST the same requestId for the other player
    A-->>T: 409 REQUEST_ID_CONFLICT

    T->>A: GET the other player
    A-->>T: 200, 20 spins left

    T->>A: GET /players/player-0
    A-->>T: 404 PLAYER_NOT_FOUND

    T->>A: POST a spin without requestId
    A-->>T: 400

    loop 19 times
        T->>A: POST a spin with a new requestId
        A-->>T: 200, one spin less
    end

    T->>A: POST one more spin
    A-->>T: 409 NO_SPINS_LEFT

    A--)O: spans, exported by the Java agent
    Note over T,O: each case links to its trace in Grafana on :3002
```

## NFT with k6

`nft-test/scripts/run-nft.sh [profile]` runs k6 in Docker on the `observability_default` network. It checks that the app answers `/actuator/health`, then k6 sends `POST /players/{playerId}/spins` for random players and writes its metrics straight to Mimir.

```mermaid
flowchart LR
    script["run-nft.sh"]
    k6["k6 container<br/>spin-load.js"]
    app["lucky-draw :8085"]
    postgres[("Postgres :5435")]
    mimir["Mimir :9009"]
    grafana["Grafana :3002<br/>NFT results"]

    script -->|"GET /actuator/health"| app
    script -->|"docker run"| k6
    k6 -->|"POST spins via host.docker.internal"| app
    app -->|"JDBC"| postgres
    k6 -->|"remote write every 5s"| mimir
    grafana -->|"queries"| mimir
```

| Profile | Spins per second | Length |
| --- | --- | --- |
| `smoke` | 10 | 30 s |
| `load` (default) | up to 100 | 60 s |
| `stress` | up to 200, 500, 1000, 1500 | 120 s |
| `spike` | 50, spike to 800, back to 50 | 70 s |

A run passes when p95 is under 100 ms, p99 is under 200 ms, fewer than 1% of requests fail and more than 99% of the checks pass. Each run is tagged with `testid`, `profile` and `triggered_by` (`TRIGGERED_BY`, default the current user).

Results appear in the terminal and in the [NFT results dashboard](http://localhost:3002/d/nft-results), next to server panels for lock waits, the connection pool and JVM CPU. The script prints the link for its run. Profiles and thresholds are described in [nft-test/README.md](nft-test/README.md).

## Run everything

Needs JDK 25, Docker (running), Python 3.9 or later and `curl`. Start from the repository root.

1. Start the observability stack.

   ```bash
   docker compose -f observability/compose.yaml up -d
   ```

2. Start the database and the app on port 8085. Keep this terminal open.

   ```bash
   ./observability/scripts/run-app.sh
   ```

3. In another terminal, run the end-to-end test.

   ```bash
   ./e2e-api-test/run_e2e.py
   ```

4. Run the NFT.

   ```bash
   ./nft-test/scripts/run-nft.sh load
   ```

5. Optional: the 60 second load test with the invariant check.

   ```bash
   ./observability/scripts/run-test.sh
   ```

Run steps 3 to 5 one at a time, because they share the app and its database.

Also optional, and independent of the steps above:

- [Swagger UI](api-contracts/README.md) on port 8088.
- [Lab dashboard](lucky-draw/README.md#lab-dashboard) on port 8087.

To stop, press Ctrl+C in the app terminal, then:

```bash
docker compose -f observability/compose.yaml down
docker compose -f lucky-draw/compose.yaml down
```

## Ports

| Port | What |
| --- | --- |
| 3002 | Grafana |
| 4317, 4318 | Alloy OTLP, gRPC and HTTP |
| 5435 | Postgres |
| 5436 | Postgres of `pizza-delivery` |
| 8080 | App with `bootRun` |
| 8081 to 8084 | `pizza-delivery` services: order, payment, kitchen, delivery |
| 8085 | App with `run-app.sh` |
| 8087 | Lab dashboard |
| 8088 | Swagger UI |
| 8101 and up | App instances started by the lab dashboard |
| 9092 | Kafka of `pizza-delivery` |
| 12345 | Alloy UI |

Mimir (9009), Loki (3100) and Tempo (3200) are reachable only inside the Docker network.
