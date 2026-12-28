# e2e-api-test

End-to-end API test of `lucky-draw` in Python, standard library only. It calls an API, checks the status and body, moves to the next API and writes an HTML report.

## Run

Start the stack and the app as described in [observability](../observability/README.md), then:

```bash
./run_e2e.py
```

It needs Python 3.9 or later and nothing to install. The exit code is `1` when a test case fails.

| File | Holds |
| --- | --- |
| `run_e2e.py` | The test cases |
| `runner.py` | Steps, checks and terminal output |
| `client.py` | The API calls |
| `report.py` | The HTML report |

## Test cases

| Test case | Steps |
| --- | --- |
| A player spins and sees it in the history | read the player, spin, read the history |
| Repeating a request does not spin twice | spin, send the same request again, read the history |
| A request ID cannot be used by another player | spin, reuse the ID for a second player (`409`), read the second player |
| Unknown players and invalid requests are rejected | unknown player (`404`), spin without a request ID (`400`) |
| A player with no spins left is rejected | 20 spins, then one more (`409`) |

Each case uses its own players with all spins left.

## Report

Each run writes `reports/<time>.html` and copies it to `reports/latest.html`:

```bash
open reports/latest.html
```

| In the report | Means |
| --- | --- |
| Banner | How many test cases failed, with a link to each failed step |
| Green step | The status and body matched |
| Red step | The first step of a case that did not match, with what was expected, the request and the response |
| Grey step | Not called, because an earlier step of the same case failed |

A failed case does not stop the other cases. Click a step to see its request and response. Each case links to its own trace in Grafana, which shows the SQL behind every call.

## Configuration

| Variable | Default | Meaning |
| --- | --- | --- |
| `APP_URL` | `http://localhost:8085` | App under test |
| `GRAFANA_URL` | `http://localhost:3002` | Used in the trace links |
| `TRIGGERED_BY` | the current user | Name shown in the report |

A load test running at the same time can spin a chosen player and fail a step.
