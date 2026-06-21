---
phase: 01-persistence-foundation
plan: 05
subsystem: persistence
tags: [testcontainers, postgresql, flyway, ci, portability]

requires: [01-02 Flyway V1 + repository]
provides:
  - MigrationPostgresIT (real PG via @ServiceConnection)
  - .github/workflows/ci.yml (JDK 21 + mvn verify)
affects: [DATA-04 future PG switch]

requirements-completed: [DATA-02]

duration: 30min
completed: 2026-06-21
---

# Phase 1 Plan 05: Testcontainers PG + CI Summary

**Same Flyway V1 migration verified on real PostgreSQL (Testcontainers + Podman) with jsonb JSON round-trip; CI runs `mvn verify` on JDK 21.**

## Accomplishments
- `MigrationPostgresIT`: `@ServiceConnection PostgreSQLContainer postgres:16-alpine`; seed + JSON round-trip on real PG.
- `spring.flyway.placeholders.jsonFormat=""` override for PG (pairs with H2 `FORMAT JSON` from 01-02).
- `.github/workflows/ci.yml`: ubuntu-latest, GraalVM JDK 21, `./mvnw -B verify`.

## Deviation (Rule 3)
- **V1 `RANDOM_UUID()` default**: PostgreSQL lacks `RANDOM_UUID()` in default expressions. Removed column default; seed uses explicit UUID `00000000-0000-0000-0000-000000000001` (matches RESEARCH example). JPA `@GeneratedValue(UUID)` covers app inserts.

## Task Commits
- `test(pg): Testcontainers PG migration IT + CI verify (01-05); portable V1 UUID`

## Verify
- Local `mvn verify` green with Podman (`DOCKER_HOST` + `TESTCONTAINERS_RYUK_DISABLED=true`).

## Self-Check: PASSED
