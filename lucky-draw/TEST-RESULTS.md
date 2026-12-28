# D1 test results

Tested on 2026-12-28 with the dashboard scenarios, on an M2 Pro (10 cores, 32 GiB) with Docker at 5 CPUs and 4.8 GiB. Postgres had 2 CPUs and 2 GiB. Each app instance had the JVM settings for 2 CPUs and 2 GiB (see the README). The load generator ran on the same machine.

## Verdict

- **Good: the data was correct in every run.** Stock, balances, request IDs, answered spins and the player limit passed, also under overload and after `kill -9`.
- **Good: light load is fast.** The smoke run (100 per second) had a p99 of 73 ms, and duplicate requests (500 per second) 16 ms.
- **Bad: overload is not handled.** Spins wait, then time out or are refused. None gets a `503`.
- **Bad: more instances answer fewer spins.** They all wait for the same prize stock row.
- **Unstable: p99 at 700 spins per second** was 429 ms, 327 ms and 9 ms in three runs.

## Scenarios

| Scenario | What it tested | Answered/s | p99 | Result |
| --- | --- | --- | --- | --- |
| Smoke | 100/s, 1 instance | 100 | 73 ms | Good |
| Duplicate requests | 100 IDs/s, each sent 5 times at once | 500 | 16 ms | Good: one stored spin per ID |
| Steady load | 700/s, p99 under 200 ms | 685 to 700 | 9 to 429 ms | Unstable: 1 of 3 runs passed |
| Sell out | 700/s with stock divided by 100 | 647 to 700 | 13 ms to 2.1 s | Good: all four prizes sold out exactly. Latency varied |
| Crash | 400/s, `kill -9` halfway, restart | 371 | 68 ms | Good: 7414 of 8000 answered, none of them lost. The rest failed while the app was down |
| Overload | 1500/s, 1 instance | 499 | 9.9 s | Bad: 15025 of 30000 failed, none with a `503` |
| Two instances | 1500/s, 2 instances | 442 | 9.9 s | Bad: 16746 of 30000 timed out |
| Four instances | 1500/s, 4 instances | 381 | 9.9 s | Bad: 18712 of 30000 failed |

The dashboard marks the two and four instance runs as passed, because they only check that the data is correct.

p99 covers answered spins only. The load generator gives up after 10 seconds, so 9.9 s means the real wait was at the limit or beyond.

## Why

| Finding | Reason | Evidence | Fix to try |
| --- | --- | --- | --- |
| Data stays correct | One transaction per spin, row locks and a unique `request_id` | All checks passed | Keep |
| More instances are slower | Every instance waits for the same stock row, mostly `VOUCHER_20K` | Peak sessions waiting on a lock: 8, 18, 39 for 1, 2, 4 instances | D2: take the stock last |
| No `503` | D1 has no limit on waiting requests | 0 responses with `503` | Reject when too many spins are in flight |
| p99 varies | Probably other work on the machine: the slow runs came while the load average was higher. Not proven | 1 minute load average: 6.6 after the slow steady rerun, 2.9 to 3.7 after the three fast reruns | Run on a quiet machine, several times |

## Effect of the resource limits

Answered spins per second at 1500 offered:

| Instances | Without limits | With limits |
| --- | --- | --- |
| 1 | 924 | 499 |
| 2 | 659 | 442 |
| 4 | 454 | 381 |

Which of the two limits costs more was not measured. Compare new levels only with runs that had the same limits.

## Not tested

- N7 (dead instance replaced) starts at D7 and N8 (spin without the database) at D5.
- N6 compares levels, and D1 is the first.
- The scenarios do not compare the answers of retried requests, or check that a sold out prize gives the next lower tier. The integration tests cover both, and the rejection before the start.
- Apart from steady load and sell out, each scenario ran once with these limits.
