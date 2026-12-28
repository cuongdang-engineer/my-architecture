# NFT test: spin endpoint

A k6 load test of `POST /players/{playerId}/spins`. One command runs it and prints a link to the Grafana dashboard.

## Run

Start the observability stack (`../observability/compose.yaml`) and the app (`../observability/scripts/run-app.sh`), then:

```bash
scripts/run-nft.sh            # load
scripts/run-nft.sh smoke
```

The command prints a live dashboard link at the start and the link of the finished run at the end. No login is needed. It exits with a non-zero code when a threshold fails.

| Variable       | Default                 | Meaning                       |
|----------------|-------------------------|-------------------------------|
| `APP_PORT`     | `8085`                  | Port of the app on this host  |
| `GRAFANA_URL`  | `http://localhost:3002` | Base of the printed links     |
| `TRIGGERED_BY` | `whoami`                | Name shown as who ran the test |

## Profiles

Rates are new requests per second. Every profile starts at 10.

| Profile          | Shape                                        | Duration |
|------------------|----------------------------------------------|----------|
| `smoke`          | 10                                           | 30 s     |
| `load` (default) | ramp to 100, hold                            | 60 s     |
| `stress`         | 200, 500, 1000, 1500, each step a 30 s ramp  | 2 min    |
| `spike`          | 50, jump to 800 for 20 s, back to 50         | 70 s     |

## Thresholds

| Metric                    | Limit    |
|---------------------------|----------|
| Latency p95               | < 100 ms |
| Latency p99               | < 200 ms |
| Failed requests           | < 1%     |
| Responses with status 200 | > 99%    |

## Dashboard

[NFT results](http://localhost:3002/d/nft-results), defined in `dashboards/nft-results.json`. Pick a run with the `Run` variable.

- Who triggered the run and which profile.
- Requests, succeeded, failed, error rate.
- Latency p50, p95, p99, average, peak requests per second, dropped requests (load k6 could not send).
- Over time: successes and errors, latency percentiles, status codes, virtual users.
- Server side: lock waits, connection pool, JVM CPU.
- Run history of the last 7 days. Click a run id to open it with its own time window. The list ends at the end of the time range on screen, so choose a recent range to see newer runs.

k6 sends its metrics to Mimir with Prometheus remote write, tagged `testid`, `profile` and `triggered_by`.
