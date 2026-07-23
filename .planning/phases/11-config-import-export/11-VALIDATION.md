---
phase: 11
slug: config-import-export
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-23
---

# Phase 11 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (surefire/failsafe); Vitest 4; Playwright 1.61 |
| **Config file** | `pom.xml`; `mock-board-ui/vitest.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `mvn -q -Dtest=ImportExportApiTest test` && `cd mock-board-ui && npm test -- ConfigMigrationPage` |
| **Full suite command** | `mvn verify` && `cd mock-board-ui && npm test && npm run test:e2e` |
| **Estimated runtime** | ~120–300 seconds (full); ~30–60s quick |

---

## Sampling Rate

- **After every task commit:** Run targeted surefire/Vitest for touched surface
- **After every plan wave:** Run `ImportExportApiTest` + `ConfigMigrationPage` Vitest
- **Before `/gsd-verify-work`:** Full suite must be green (`mvn verify` + UI unit + Playwright imex)
- **Max feedback latency:** 120 seconds (quick path)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 11-W0-01 | 00 | 0 | IMEX-01..05 | — | N/A | stubs | Wave 0 create test files | ❌ W0 | ⬜ pending |
| 11-01-* | 01 | 1 | IMEX-01, IMEX-04 | V5 | schemaVersion gate + size limit | API | `mvn -Dtest=ImportExportApiTest#export* test` | ❌ W0 | ⬜ pending |
| 11-02-* | 02 | 2 | IMEX-02, IMEX-03, D-10 | V5/V7 | transactional rollback; ProblemDetail | API | `mvn -Dtest=ImportExportApiTest#* test` | ❌ W0 | ⬜ pending |
| 11-03-* | 03 | 3 | IMEX-05, D-09, D-13..16 | Accidental wipe | confirm「替换」UI-only | Vitest | `npm test -- ConfigMigrationPage` | ❌ W0 | ⬜ pending |
| 11-04-* | 04 | 4 | D-17, SC-6 | — | LIVE rebuild after import | IT/E2E | `mvn -Dtest=ImportExportRoundTripIT test` + `npm run test:e2e -- imex.spec.ts` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner must refine Task IDs to match actual PLAN.md task IDs after planning.*

---

## Wave 0 Requirements

- [ ] `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — IMEX-01..05 API behaviors
- [ ] `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — export → clear → import → mock hit
- [ ] `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` — confirm word, preview actions, error/success
- [ ] `mock-board-ui/e2e/imex.spec.ts` — Playwright round-trip journey
- [ ] `src/test/resources/imex/` — golden package JSON fixtures

*Framework already installed — no Vitest/Playwright install Wave 0.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual layout of「配置迁移」page | UI-SPEC | Pure visual (colors/spacing) exempt from automated-testing.mdc | Human UI-SPEC sign-off after UI-SPEC exists |

*Interactive behaviors (submit, validation, API errors, list refresh) remain automated.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
