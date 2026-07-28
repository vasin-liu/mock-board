---
phase: 8
slug: postgresql
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-07-02
updated: 2026-07-28
---

# Phase 8 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Closed 2026-07-28 (Phase 12.2): evidence mapped from existing ITs — no new DATA-* tests.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + Spring Boot 4.1.0 Test + Testcontainers 2.0.5 |
| **Config file** | `pom.xml` surefire/failsafe split |
| **Quick run command** | `./build.ps1 -q test` (H2 unit `*Test` only) |
| **Full suite command** | `./build.ps1 verify` |
| **Phase 8 PG gate** | `.\build.ps1 -q -DskipTests '-Dit.test=MigrationPostgresIT,PostgresSmokeIT,ProfileDatasourceIT' '-Dfrontend.skip=true' verify` |
| **Estimated runtime** | ~120 seconds (includes Testcontainers PG ITs) |

---

## Sampling Rate

- **After every task commit:** `./build.ps1 -q -Dit.test=<ChangedIT> verify` when touching PG path
- **After every plan wave:** `./build.ps1 verify`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 08-01-01 | 01 | 1 | DATA-04 | T-08-01 / — | DS creds via env only | integration | `.\build.ps1 -q -Dit.test=PostgresSmokeIT '-Dfrontend.skip=true' verify` | ✅ | ✅ green |
| 08-01-02 | 01 | 1 | DATA-05 | — | N/A | integration | `.\build.ps1 -q -Dit.test=MigrationPostgresIT '-Dfrontend.skip=true' verify` (`flywayAppliesV1ThroughV3OnRealPostgres`) | ✅ | ✅ green |
| 08-02-01 | 02 | 2 | DATA-06 | T-08-02 | Actuator health,info only | integration | `PostgresSmokeIT.actuatorHealthReportsUpOnPostgres` + `docs/DEPLOY.md` + `podman compose config` | ✅ | ✅ green |
| 08-02-02 | 02 | 2 | DATA-07 | — | H2 default unchanged | unit/IT | `.\build.ps1 -q -Dit.test=ProfileDatasourceIT test` (`defaultProfileUsesH2Datasource`) | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `src/main/resources/application-postgres.yml` — DATA-04/06
- [x] `src/test/java/com/mockboard/PostgresSmokeIT.java` — DATA-05 smoke
- [x] `MigrationPostgresIT` V1–V3 schema assertions — DATA-05
- [x] `docker-compose.yml` — DATA-06 deploy reference
- [x] `docs/DEPLOY.md` — DATA-06/07
- [x] `scripts/start-dev.ps1 -Postgres` — D-03
- [x] Dockerfile dual-mode comments/ENV docs (if needed) — D-13

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| docker-compose up end-to-end | DATA-06 | Compose wiring not in CI | `docker compose up -d`; curl actuator health |
| SSL JDBC URL example | DATA-06 | Cloud PG varies | Follow DEPLOY.md `sslmode=require` section |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-07-28 (Phase 12.2 — evidence from existing PG ITs / compose / DEPLOY)
