# mock-board

Third-party API mock and response service for development teams and QA.

## Deployment

mock-board defaults to **H2** for local development (no profile). For **PostgreSQL** production deployments, activate the `postgres` Spring profile.

See **[docs/DEPLOY.md](docs/DEPLOY.md)** for environment variables, Docker Compose, health checks, and H2→PostgreSQL guidance.

## Compatibility / Import-Export

See **[docs/imex-compatibility.md](docs/imex-compatibility.md)** for schemaVersion 1 additive rules, JSON_ASSERT round-trip expectations, and older-runtime fail-loud (never silent strip).
