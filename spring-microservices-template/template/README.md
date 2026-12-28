# lab-template

Microservices in one Gradle build: Spring Boot 4.2 on Java 25, PostgreSQL per service, HTTP and Kafka between services.

## Requirements

- JDK 25
- Docker, running

## Commands

```bash
docker compose up -d
```

Run each service in its own terminal.

```bash
./gradlew :inventory:bootRun
```

```bash
./gradlew :order:bootRun
```

```bash
curl -X POST http://localhost:8081/orders -H 'Content-Type: application/json' -d '{"productId":"book","quantity":2}'
```

```bash
curl http://localhost:8082/stock/book
```

```bash
./gradlew test
```

## Modules

| Gradle module | Application |
| --- | --- |
| `order` | port 8081 |
| `inventory` | port 8082 |

Services share no code. Each one defines its own DTOs for the HTTP responses and Kafka events it uses, so a changed field must be changed on both sides.

`order` and `inventory` are samples. Replace them with the lab's own services, and list each one in `settings.gradle`, with a database in `compose.yaml`.

## Layers

| Package | Holds | May call |
| --- | --- | --- |
| `controller`, `listener` | HTTP endpoints and Kafka listeners | `service` |
| `service` | business rules and transactions | `repository` |
| `repository` | all outbound IO: database, HTTP, Kafka producer | |
| `dto` | request, response and event records | |
| `config` | bean configuration | |

## How the services talk

1. `POST /orders` calls `GET /stock/{productId}` on `inventory` over HTTP.
2. With enough stock, `order` publishes `OrderPlaced` to the `order.placed` topic and waits for the broker to confirm.
3. `inventory` consumes it and reserves the stock.

## What the sample leaves out

- `schema.sql` creates the tables at startup. Use migrations once the schema changes.
- The stock check and the reservation are separate steps, so concurrent orders can oversell.
- `order` saves the order and then publishes. A crash in between leaves an order without an event, which an outbox prevents.
- A failed record is retried and then logged and skipped. There is no dead letter topic.

## Configuration

| Variable | Service | Default |
| --- | --- | --- |
| `SERVER_PORT` | both | `8081`, `8082` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | both | the `compose.yaml` databases |
| `KAFKA_BOOTSTRAP_SERVERS` | both | `localhost:9092` |
| `INVENTORY_URL` | `order` | `http://localhost:8082` |

HTTP client timeouts are `spring.http.clients.connect-timeout` (1s) and `read-timeout` (2s) in `order`.

Health: `/actuator/health`.
