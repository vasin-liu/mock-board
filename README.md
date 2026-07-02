# mock-board

Third-party API mock and response service for development teams and QA.

## Deployment

mock-board defaults to **H2** for local development (no profile). For **PostgreSQL** production deployments, activate the `postgres` Spring profile.

See **[docs/DEPLOY.md](docs/DEPLOY.md)** for environment variables, Docker Compose, health checks, and H2→PostgreSQL guidance.
