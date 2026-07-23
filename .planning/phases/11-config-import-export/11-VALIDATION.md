---
phase: 11
slug: config-import-export
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-07-23
updated: 2026-07-24
---

# Phase 11 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (surefire/failsafe); Vitest 4; Playwright 1.61 |
| **Config file** | `pom.xml`; `mock-board-ui/vitest.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `./build.ps1 -q -Dtest=ImportExportApiTest test` && `cd mock-board-ui; npm test -- ConfigMigrationPage --run` |
| **Full suite command** | Vitest → ApiTest/IT → Playwright (see phase gate 11-09) |
| **Estimated runtime** | ~120–300 seconds (full); ~30–60s quick |

---

## Sampling Rate

- **After every task commit:** Run targeted surefire/Vitest for touched surface
- **After every plan wave:** Run `ImportExportApiTest` + `ConfigMigrationPage` Vitest (from wave 8+)
- **Before `/gsd-verify-work`:** Full suite must be green in order **Vitest → ApiTest/IT → Playwright**
- **Max feedback latency:** 120 seconds (quick path)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 11-01-T1 | 01 | 1 | IMEX-04 | — | golden fixtures | fixtures | `Test-Path src/test/resources/imex/*.json` | ✅ | ✅ green |
| 11-01-T2 | 01 | 1 | IMEX-01..05, D-18 | — | Nyquist stubs | stubs | stub file existence check | ✅ | ✅ green |
| 11-02-T1 | 02 | 2 | IMEX-04, D-04 | T-11-02 | schemaVersion DTO | compile | `./build.ps1 -q -DskipTests compile` | ✅ | ✅ green |
| 11-03-T1 | 03 | 3 | IMEX-04, IMEX-05 | T-11-03/04 | ProblemDetail + max-bytes | compile | `./build.ps1 -q -DskipTests compile` | ✅ | ✅ green |
| 11-04-T* | 04 | 4 | IMEX-01, IMEX-04 | T-11-05 | export schemaVersion | API | `./build.ps1 -q -Dtest=ImportExportApiTest#export* test` | ✅ | ✅ green |
| 11-05-T* | 05 | 5 | IMEX-03, IMEX-04 | T-11-03b/07 | preview read-only + size gate | API | `./build.ps1 -q -Dtest=ImportExportApiTest#preview*,rejectSchemaVersion test` | ✅ | ✅ green |
| 11-06-T* | 06 | 6 | IMEX-02, D-10, D-17 | T-11-09/13 | transactional REPLACE; LIVE rebuild | API | `./build.ps1 -q -Dtest=ImportExportApiTest#merge*,replace* test` | ✅ | ✅ green |
| 11-07-T* | 07 | 7 | IMEX-05, D-13 | T-11-06b | nav `/migration` + imex client | Vitest/tsc | `cd mock-board-ui; npx tsc --noEmit -p tsconfig.json; npm test -- App.smoke --run` | ✅ | ✅ green |
| 11-08-T1 | 08 | 8 | IMEX-01, D-01..03 | — | Export Card UX | tsc | `cd mock-board-ui; npx tsc --noEmit -p tsconfig.json` | ✅ | ✅ green |
| 11-08-T2 | 08 | 8 | IMEX-02/03/05, D-09 | T-11-09b | Import UX + D-09 Vitest | Vitest | `cd mock-board-ui; npm test -- ConfigMigrationPage --run` | ✅ | ✅ green |
| 11-09-T1 | 09 | 9 | IMEX-05, D-16, D-18 | — | Full ConfigMigrationPage suite | Vitest | `cd mock-board-ui; npm test -- ConfigMigrationPage --run` | ✅ | ✅ green |
| 11-09-T2 | 09 | 9 | D-17, D-18, SC-6 | T-11-16 | RoundTrip IT + Playwright (last) | IT/E2E | Vitest already green → failsafe RoundTripIT → `npm run test:e2e -- imex.spec.ts` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Verify order for phase gate: Vitest → ApiTest/IT → Playwright.*

---

## Wave 0 Requirements

- [x] `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — IMEX-01..05 API behaviors
- [x] `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — export → clear → import → mock hit
- [x] `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` — confirm word, preview actions, error/success
- [x] `mock-board-ui/e2e/imex.spec.ts` — Playwright round-trip journey
- [x] `src/test/resources/imex/` — golden package JSON fixtures

*Framework already installed — no Vitest/Playwright install Wave 0.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual layout of「配置迁移」page | UI-SPEC | Pure visual (colors/spacing) exempt from automated-testing.mdc | Human UI-SPEC sign-off after UI-SPEC exists |

*Interactive behaviors (submit, validation, API errors, list refresh) remain automated.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] Phase gate verify order: Vitest → ApiTest/IT → Playwright
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** phase gate 11-09 greens (Vitest 7/7, RoundTrip IT 1/1, Playwright imex journey)
