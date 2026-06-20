---
phase: 1
slug: persistence-foundation
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-06-20
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (backend) / Vitest (frontend) / Playwright (E2E) |
| **Config file** | none — Wave 0 installs (pom.xml test deps, vitest.config, playwright.config) |
| **Quick run command** | `mvn -q -Dtest=*Test test` |
| **Full suite command** | `mvn -q verify` (includes Testcontainers-PG integration tests) |
| **Estimated runtime** | ~60–180 seconds (longer when Testcontainers pulls PG image) |

---

## Sampling Rate

- **After every task commit:** Run `mvn -q -Dtest=*Test test`
- **After every plan wave:** Run `mvn -q verify`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 1-01-xx | 01 | 1 | DATA-01 | T-1-xx / — | App boots on JDK 21 + Boot 4.1; Actuator health 200 | integration | `mvn -q verify` | ❌ W0 | ⬜ pending |
| 1-02-xx | 02 | 2 | DATA-02 | T-1-xx / — | Entity persists to H2 (JSON column), survives restart | integration | `mvn -q -Dtest=*RepositoryTest test` | ❌ W0 | ⬜ pending |
| 1-03-xx | 03 | 2 | DATA-03 | T-1-xx / — | Flyway migration passes on real PG via Testcontainers | integration | `mvn -q verify` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Task IDs are placeholders — finalize against the planner's PLAN.md task numbering during execution.*

---

## Wave 0 Requirements

- [ ] `pom.xml` — JUnit Jupiter 6, MockMvc/RestAssured, Testcontainers-PostgreSQL, Flyway test deps
- [ ] `src/test/resources/` — shared test config (H2 MODE=PostgreSQL + Testcontainers-PG profiles)
- [ ] `mock-board-ui` — Vitest + Playwright config + CI hooks (framework install)

*The link "建接口 → 调用 → 断言" E2E chain is only complete in Phase 2; Phase 1 installs the harness and CI hooks.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| 团队成员浏览器访问同一后端、共享同一套配置 | DATA-03 (success criterion 4) | Requires a deployed instance + multiple clients; not unit-testable | Deploy single jar / Docker image, open admin UI from two machines, confirm same seeded Mock config visible |

*Deployment-shared-access is validated manually; persistence + migration portability are automated.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
