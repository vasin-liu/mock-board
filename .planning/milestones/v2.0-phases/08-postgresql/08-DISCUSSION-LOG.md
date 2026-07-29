# Phase 8: PostgreSQL 生产数据库 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-01
**Phase:** 8-PostgreSQL 生产数据库
**Areas discussed:** Profile switch model, H2→PG data migration (DATA-07), PG test coverage (DATA-05), Deployment packaging, Connection config & secrets

---

## Profile switch model

| Option | Description | Selected |
|--------|-------------|----------|
| Named Spring profile | `SPRING_PROFILES_ACTIVE=postgres` + `application-postgres.yml` | ✓ |
| Env-only override | No profile; datasource URL/driver only | |
| Both documented | Profile happy path + raw env for K8s | |

**Follow-up decisions:**
- Profile name: **`postgres`**
- Default: **no profile = H2** (existing dev unchanged)
- Dev script: **`start-dev.ps1 -Postgres`** flag

**User's choice:** Named profile with `postgres` name, H2 when unset, update start-dev script.

---

## H2→PG data migration (DATA-07)

| Option | Description | Selected |
|--------|-------------|----------|
| Reconfigure + start fresh | Empty PG, recreate mocks in UI | ✓ |
| Manual SQL/export guidance | Power-user docs only | |
| Block until Phase 11 IMEX | No PG prod until import/export | |

**Follow-up decisions:**
- Docs: **short section** (not full runbook)
- H2 file: **preserved** when switching to PG
- Phase 11: **note IMEX** for bulk migration

**User's choice:** Start fresh official path; short docs; H2 untouched; forward pointer to IMEX.

---

## PG test coverage (DATA-05)

| Option | Description | Selected |
|--------|-------------|----------|
| Extend MigrationPostgresIT V1–V3 | All migrations on real PG | ✓ |
| PG smoke IT | Startup + admin + dispatch | ✓ |
| Full *IT suite on PG | All 11 IT classes | |
| Migration IT only | No functional PG tests | |

**Follow-up decisions:**
- CI: **`mvn verify` required**
- Image: **`postgres:16-alpine`**

**User's choice:** V1–V3 migration IT + smoke IT; verify gate; PG 16.

---

## Deployment packaging

| Option | Description | Selected |
|--------|-------------|----------|
| docker-compose app+PG | Reference team deploy | ✓ |
| Dual-mode Dockerfile | H2 volume default + compose PG override | ✓ |
| docs/DEPLOY.md | Dedicated deploy guide | ✓ |
| Named Docker volume | PG persistence | ✓ |

**User's choice:** Full compose reference, dual Dockerfile, DEPLOY.md, named volume.

---

## Connection config & secrets

| Option | Description | Selected |
|--------|-------------|----------|
| YAML + env placeholders | `application-postgres.yml` + var table | ✓ |
| Spring standard env vars | `SPRING_DATASOURCE_*` | ✓ |
| Standard Actuator health | DB UP/DOWN | ✓ |
| SSL in docs only | JDBC `sslmode` examples | ✓ |

**User's choice:** Profile YAML with placeholders; Spring env names; default health; SSL documented not coded.

---

## Claude's Discretion

HikariCP defaults, smoke IT structure, compose app image strategy, DEPLOY.md outline — per CONTEXT.md.

## Deferred Ideas

- Bulk data migration tooling → Phase 11 IMEX
- Full IT suite on PostgreSQL
- Separate SSL profile YAML
- PostgreSQL 17 / version matrix
