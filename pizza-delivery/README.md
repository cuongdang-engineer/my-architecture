# pizza-delivery

Lab for a saga across four services. Each service has its own database and reacts to the events of the others on Kafka. No service coordinates the flow (choreography). When a step fails, the services that already did their part undo it.

## Requirements

- JDK 25
- Docker, running
- Python 3.9 or later, for the end-to-end test

## Run

```bash
docker compose up -d --wait
```

```bash
./gradlew bootRun --parallel --max-workers=8
```

Open http://localhost:8081 and place an order. A normal order takes about 20 seconds.

The second command runs all four services in one terminal. To stop and start them separately, use one terminal per service:

```bash
./gradlew :kitchen:bootRun
```

The API contract of the order service is in [`../api-contracts`](../api-contracts/README.md).

## Test

```bash
./gradlew build
```

The tests start their own Kafka and Postgres in Docker.

With the services running, the end-to-end test places one order for each value of `simulateFailure`. It waits for the final status and checks the state in all four services:

```bash
./e2e-test/run_e2e.py
```

It takes about a minute. The exit code is `1` when a test case fails. `ORDER_URL`, `PAYMENT_URL`, `KITCHEN_URL` and `DELIVERY_URL` change the addresses.

## Stop

Press Ctrl+C in the service terminals, then remove the containers and their data:

```bash
docker compose down -v
```

`docker compose stop` keeps the data.

## Modules

| Module | Port | Owns | API |
| --- | --- | --- | --- |
| `order` | 8081 | Orders, the timeline and the web page | `POST /orders`, `GET /orders/{orderId}` |
| `payment` | 8082 | Charges and refunds | `GET /payments/{orderId}` |
| `kitchen` | 8083 | Kitchen tickets | `GET /tickets/{orderId}` |
| `delivery` | 8084 | Deliveries | `GET /deliveries/{orderId}` |
| `event-support` | none | Library: outbox, duplicate check, retries and dead letters | none |

Kafka runs on port 9092 and Postgres on port 5436. The four databases share one Postgres container to save memory. Each service has its own user, which cannot connect to the other databases.

`event-support` holds technical code only. Event names and payloads are defined in each service, so the services share no contract code.

## How the saga works

All events go to one topic, `pizza.order-events`. The diagram shows a normal order. Every service reads every event, but only the ones that lead to a step are drawn. The order service also saves each event in the timeline of the order.

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser
    participant O as order
    participant P as payment
    participant K as kitchen
    participant D as delivery

    B->>O: POST /orders
    O-->>B: 201
    par
        O--)P: OrderReceived
    and
        O--)K: OrderReceived
        Note over K: ticket waits for payment
    and
        O--)D: OrderReceived
        Note over D: delivery waits for pizza
    end
    P--)K: PaymentAuthorized
    K--)O: KitchenAccepted
    Note over K: 3 s
    K--)O: PreparationStarted
    Note over K: 6 s
    K--)D: PizzaPrepared
    Note over D: 4 s
    D--)O: DeliveryStarted
    Note over D: 6 s
    D--)O: OrderDelivered
    B->>O: GET /orders/{orderId}, repeated
    O-->>B: 200, DELIVERED
```

`simulateFailure` in `POST /orders` picks the step that fails:

| `simulateFailure` | Failure event | Compensation | Payment | Ticket | Delivery |
| --- | --- | --- | --- | --- | --- |
| `NONE` | none | none | `AUTHORIZED` | `PREPARED` | `DELIVERED` |
| `PAYMENT` | `PaymentFailed` | none, nothing was charged | `FAILED` | `CANCELLED` | `CANCELLED` |
| `KITCHEN` | `KitchenRejected` | `PaymentRefunded` | `REFUNDED` | `REJECTED` | `CANCELLED` |
| `DELIVERY` | `DeliveryFailed` | `PaymentRefunded` and `PizzaDiscarded`, in any order | `REFUNDED` | `DISCARDED` | `FAILED` |

The last three columns are the final states in each service.

The order status is computed from the timeline:

| Status | When |
| --- | --- |
| `IN_PROGRESS` | No failure and not delivered yet |
| `DELIVERED` | `OrderDelivered` arrived |
| `CANCELLING` | A step failed and a compensation is still missing |
| `CANCELLED` | A step failed and all its compensations arrived |

## How it stays reliable

- **Outbox**: a state change and its event are saved in one database transaction. A relay reads the `outbox` table in ID order, sends each event to Kafka and deletes it after Kafka confirms it. If Kafka is down, the events wait in the table.
- **One relay at a time**: a Postgres advisory lock lets one instance of a service publish at a time. This keeps the events in order.
- **Duplicates**: an event can arrive more than once, for example when the relay stops between sending and deleting. Each service saves the event ID in `processed_event` in the same transaction as the change, and skips an ID it already has. State changes also check the current status, so a late event changes nothing.
- **Order of events**: the key of every event is the order ID, so the events of one order are in one partition and are read in order. This works only within one topic. With a topic per service, the kitchen could read `PaymentAuthorized` before `OrderReceived`. The cost of one topic is that every service reads every event.
- **Delays**: the time of the next step is stored in the database, and a scheduled job runs the steps that are due. After a restart the service continues where it stopped.
- **Retries**: when handling an event fails, it is tried again 5 times, after 0.5, 1, 2, 4 and 8 seconds. Later events in the same partition wait during that time.
- **Dead letter topics**: after the last retry the event goes to `pizza.order-events.<service>-dlt`, with its original text. An event that is not valid JSON goes there without retries. The order of that event can stay open.
- **Database down**: the event is tried again every 5 seconds without a limit. The event itself is fine, so moving it to the dead letter topic would only leave its order open.

## Recovery demo

An order waits for a service that is down and continues when it is back.

1. Start each service in its own terminal.
2. Stop `kitchen` with Ctrl+C.
3. Place an order at http://localhost:8081. It stops after `PaymentAuthorized`.
4. Start `kitchen` again:

   ```bash
   ./gradlew :kitchen:bootRun
   ```

The kitchen reads the events it missed, and the order is delivered.

## Configuration

| Variable | Default | Meaning |
| --- | --- | --- |
| `SERVER_PORT` | the port in [Modules](#modules) | HTTP port |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | the service's database in `compose.yaml` | |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka address |
| `API_DOCS_ORIGIN` | `http://localhost:8088` | Origin allowed to call the order API from Swagger UI |

Set `SERVER_PORT` and the `DB_` variables only when you start one service, because all services read the same names.

Properties in the `application.yml` of a service:

| Property | Default | Meaning |
| --- | --- | --- |
| `order.menu` | 3 products | Code, name and price of each product |
| `kitchen.accepted-time` | `3s` | From accepted to preparing |
| `kitchen.preparation-time` | `6s` | From preparing to prepared |
| `delivery.collection-time` | `4s` | From prepared to on the way |
| `delivery.travel-time` | `6s` | From on the way to delivered or failed |
| `kitchen.step-poll-interval`, `delivery.step-poll-interval` | `200ms` | How often due steps are looked up |
| `kitchen.step-batch-size`, `delivery.step-batch-size` | `100` | Most due steps done in one run |

Properties under `pizza-delivery.events`, for all services, in `event-support/src/main/resources/event-defaults.yml`. This file wins over the `application.yml` of a service.

| Property | Default | Meaning |
| --- | --- | --- |
| `topic` | `pizza.order-events` | The topic, with 3 partitions |
| `dead-letter-topic` | `pizza.order-events.<service>-dlt` | One per service |
| `relay-interval` | `200ms` | Pause between two runs of the outbox relay |
| `relay-batch-size` | `100` | Most events sent in one run |
| `retry.max-retries` | `5` | Retries before the dead letter topic |
| `retry.initial-interval` | `500ms` | Wait before the first retry |
| `retry.multiplier` | `2` | Growth of the wait after each retry |
| `retry.database-unavailable-interval` | `5s` | Wait between tries while the database is down |

## Left out

- **Cancellation by the customer.**
- **Timeouts for stuck orders.** An order waits as long as a service is down.
- **Replay from the dead letter topics.** The events stay there, and nothing sends them again.
- **Cleanup of `processed_event`.** The table grows by one row per event in every service.
- **Observability.** The services are not connected to the [Grafana stack](../observability/README.md).
