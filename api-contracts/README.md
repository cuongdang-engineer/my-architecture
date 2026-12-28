# API contracts

The OpenAPI contract of every service, viewed in one Swagger UI.

```bash
docker compose up -d
```

Open http://localhost:8088 and pick a service in the top right list.

| Contract | Service | Runs at |
| --- | --- | --- |
| `specs/lucky-draw.yaml` | `lucky-draw` | http://localhost:8080 |
| `specs/lucky-draw-lab.yaml` | `lucky-draw` lab dashboard | http://localhost:8087 |
| `specs/pizza-delivery.yaml` | `pizza-delivery` order service | http://localhost:8081 |

## Add a contract

1. Add `specs/<service>.yaml`.
2. Add it to `URLS` in `compose.yaml`, and to the table above.
3. Run `docker compose up -d` again.

Editing an existing file only needs a browser refresh.

## Call a service from the UI

"Try it out" calls the running service from the browser, so the service must allow the origin `http://localhost:8088` in CORS. `lucky-draw`, its lab dashboard and the `pizza-delivery` order service do.
