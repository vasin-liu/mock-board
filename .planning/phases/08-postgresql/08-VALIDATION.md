---
phase: 8
slug: postgresql
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-02
---

# Phase 8 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + Spring Boot 4.1.0 Test + Testcontainers 2.0.5 |
| **Config file** | `pom.xml` surefire/failsafe split |
| **Quick run command** | `./build.ps1 -q test` (H2 unit `*Test` only) |
| **Full suite command** | `./build.ps1 verify` |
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
| 08-01-01 | 01 | 1 | DATA-04 | T-08-01 / — | DS creds via env only | integration | `./build.ps1 -q -Dit.test=PostgresSmokeIT verify` | ❌ W0 | ⬜ pending |
| 08-01-02 | 01 | 1 | DATA-05 | — | N/A | integration | `./build.ps1 -q -Dit.test=MigrationPostgresIT verify` | ✅ | ⬜ pending |
| 08-02-01 | 02 | 2 | DATA-06 | T-08-02 | Actuator health,info only | integration | `./build.ps1 -q -Dit.test=PostgresSmokeIT verify` | ❌ W0 | ⬜ pending |
| 08-02-02 | 02 | 2 | DATA-07 | — | H2 default unchanged | unit | `./build.ps1 -q test` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/main/resources/application-postgres.yml` — DATA-04/06
- [ ] `src/test/java/com/mockboard/PostgresSmokeIT.java` — DATA-05 smoke
- [ ] `MigrationPostgresIT` V1–V3 schema assertions — DATA-05
- [ ] `docker-compose.yml` — DATA-06 deploy reference
- [ ] `docs/DEPLOY.md` — DATA-06/07
- [ ] `scripts/start-dev.ps1 -Postgres` — D-03
- [ ] Dockerfile dual-mode comments/ENV docs (if needed) — D-13

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| docker-compose up end-to-end | DATA-06 | Compose wiring not in CI | `docker compose up -d`; curl actuator health |
| SSL JDBC URL example | DATA-06 | Cloud PG varies | Follow DEPLOY.md `sslmode=require` section |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
