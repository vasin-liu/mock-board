# mock-board Deployment Guide

## Overview

mock-board supports two database modes:

- **H2 (default)** — embedded file database for local development. No Spring profile required.
- **PostgreSQL (`postgres` profile)** — production and team-shared deployments. Activate with `SPRING_PROFILES_ACTIVE=postgres` and standard Spring datasource environment variables.

The application code is identical in both modes; switching is configuration-only.

## H2 local development

No profile is set. Data persists under `./data/` (or `MOCKBOARD_DATA_DIR`).

```powershell
.\scripts\start-dev.ps1
```

| Setting | Value |
|---------|-------|
| Admin API | `http://localhost:18080` |
| Mock plane | `http://localhost:18081` |
| Admin UI (Vite) | `http://localhost:5173` (proxies `/api` to admin port) |
| Data directory | `./data/` via `MOCKBOARD_DATA_DIR` |

To try PostgreSQL locally, use `.\scripts\start-dev.ps1 -Postgres` (see [PostgreSQL production](#postgresql-production)).

## PostgreSQL production

Activate the `postgres` profile and provide JDBC connection details via environment variables.

| Variable | Purpose | Example |
|----------|---------|---------|
| `SPRING_PROFILES_ACTIVE` | Activate PG profile | `postgres` |
| `SPRING_DATASOURCE_URL` | JDBC URL | `jdbc:postgresql://host:5432/mockboard` |
| `SPRING_DATASOURCE_USERNAME` | DB user | `mockboard` |
| `SPRING_DATASOURCE_PASSWORD` | DB password | *(secret — inject via env)* |
| `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` | Pool size (optional) | `10` |

**Never commit production passwords to git.** Use your platform's secret manager or orchestrator env injection.

Example (shell):

```bash
export SPRING_PROFILES_ACTIVE=postgres
export SPRING_DATASOURCE_URL=jdbc:postgresql://db.example.com:5432/mockboard
export SPRING_DATASOURCE_USERNAME=mockboard
export SPRING_DATASOURCE_PASSWORD='<from-secret-manager>'
java -jar mock-board.jar
```

## Docker Compose

The repository includes a reference stack (`docker-compose.yml`) with `app` + `postgres:16-alpine`.

```bash
docker compose up -d
# or on Windows with Podman:
podman compose up -d
```

- PostgreSQL data is stored in the named volume `mockboard_pg_data` (survives `docker compose down`).
- The app waits for Postgres health before starting (avoids Flyway connection-refused races).
- Dev credentials in compose (`mockboard`/`mockboard`) are for local/team reference only — replace in production.

To run only the database (for `start-dev.ps1 -Postgres`):

```bash
docker compose up postgres -d
```

## Health check

Verify the application and database connection:

```bash
curl -s http://localhost:8080/actuator/health
```

Expect `"status":"UP"`. When connected to PostgreSQL, the response includes a database component in `UP` state.

For local dev (ports 18080/18081):

```bash
curl -s http://localhost:18080/actuator/health
```

## SSL / managed PostgreSQL

For cloud-hosted PostgreSQL, append SSL parameters to the JDBC URL. No separate Spring profile is required.

Example:

```
jdbc:postgresql://host.example.com:5432/mockboard?sslmode=require
```

Consult your provider's documentation for additional parameters (`sslrootcert`, etc.).

## Starting fresh on PostgreSQL

Official migration path when switching from H2 to PostgreSQL:

1. Set `SPRING_PROFILES_ACTIVE=postgres` and `SPRING_DATASOURCE_*` for an empty database.
2. Start the application — Flyway applies V1–V3 schema automatically.
3. Verify health: `curl http://localhost:8080/actuator/health` returns UP.
4. Recreate mock endpoints in the admin UI.

Your existing H2 files in `./data/` are **not modified** when you switch to PostgreSQL. You can return to H2 local development anytime by stopping the app and running without the `postgres` profile.

## Bulk config migration

Automated bulk export/import of mock configurations is planned for **Phase 11 (IMEX)**. Phase 8 does not include a data migration tool — use the fresh-start path above or wait for IMEX.

## Integration test environment

`mvn verify` runs PostgreSQL integration tests via Testcontainers. On Windows with Podman:

```powershell
podman machine start
$env:DOCKER_HOST = "unix://$($env:USERPROFILE)/.local/share/containers/podman/machine/podman-machine-default/podman.sock"
$env:TESTCONTAINERS_RYUK_DISABLED = "true"
.\build.ps1 verify
```

Map `DOCKER_HOST` separately from compose — Testcontainers and `docker compose`/`podman compose` may use different socket paths.
