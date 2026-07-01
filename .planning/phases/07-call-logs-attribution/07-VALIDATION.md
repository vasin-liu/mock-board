---
phase: 7
slug: call-logs-attribution
status: gate-passed
nyquist_compliant: true
wave_0_complete: true
created: 2026-07-01
---

# Phase 7 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (backend), Vitest 4.1.9 + RTL 16.3.2 (frontend), Playwright 1.61.0 (E2E) |
| **Config file** | `pom.xml` (surefire/failsafe), `mock-board-ui/vitest.config.ts`, `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `mvn test -Dtest=RequestLogWriterTest,AttributionBuilderTest` and `cd mock-board-ui && npm test -- CallLogsPage` |
| **Full suite command** | `mvn verify` and `cd mock-board-ui && npm test && npm run test:e2e` |
| **Estimated runtime** | ~120 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn test -Dtest=RequestLogWriterTest,AttributionBuilderTest` + `cd mock-board-ui && npm test -- CallLogsPage`
- **After every plan wave:** Run `mvn verify` + `cd mock-board-ui && npm test`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 07-01-01 | 01 | 1 | LOG-03 | T-7-01 | Enqueue never blocks dispatch | unit | `mvn test -Dtest=RequestLogWriterTest#enqueueNeverBlocks` | ❌ W0 | ⬜ pending |
| 07-01-02 | 01 | 1 | LOG-02 | T-7-02 | Attribution JSON built at dispatch | unit | `mvn test -Dtest=AttributionBuilderTest` | ❌ W0 | ⬜ pending |
| 07-01-03 | 01 | 2 | LOG-03 | T-7-03 | FIFO retention at 10k | integration | `mvn verify -Dit.test=RequestLogIT#retentionFifoEviction` | ❌ W0 | ⬜ pending |
| 07-01-04 | 01 | 2 | LOG-02/03 | T-7-04 | All outcomes logged with duration | integration | `mvn verify -Dit.test=RequestLogIT` | ❌ W0 | ⬜ pending |
| 07-02-01 | 02 | 1 | LOG-01 | T-7-05 | Paginated list API | integration | `mvn verify -Dit.test=RequestLogIT#listLogsPaginated` | ❌ W0 | ⬜ pending |
| 07-02-02 | 02 | 2 | LOG-01 | — | CallLogsPage RTL | unit | `cd mock-board-ui && npm test -- CallLogsPage` | ❌ W0 | ⬜ pending |
| 07-02-03 | 02 | 2 | LOG-01/02 | — | E2E call → logs → expand | e2e | `cd mock-board-ui && npm run test:e2e -- logs.spec` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` — LOG-03 enqueue/batch/drop
- [ ] `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` — LOG-02 narrative/rules
- [ ] `src/test/java/com/mockboard/admin/RequestLogIT.java` — LOG-01/02/03 API + dispatch integration
- [ ] `src/main/resources/db/migration/V3__request_log.sql` — schema prerequisite
- [ ] `mock-board-ui/src/components/CallLogsPage.test.tsx` — LOG-01 UI behaviors
- [ ] `mock-board-ui/e2e/logs.spec.ts` — E2E journey
- [ ] Extend `mock-board-ui/src/components/EndpointTable.test.tsx` — 查看日志 link

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| UI-SPEC visual layout | LOG-01 | Pure visual per automated-testing.mdc | Human sign-off on 07-UI-SPEC.md checklist |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
