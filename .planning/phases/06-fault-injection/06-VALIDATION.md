---
phase: 6
slug: fault-injection
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-06-30
---

# Phase 6 — Validation Strategy

> Per-phase validation contract for FAULT-01/02/03 with D-35 hard gate enforcement.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (Surefire), Failsafe `*IT.java`, Vitest + RTL, Playwright, playwright-cli |
| **Config file** | `pom.xml`; `mock-board-ui/vite.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `mvn test -Dtest=DelaySchedulerTest` + `cd mock-board-ui && npm test -- EndpointDrawer.test.tsx` |
| **Full suite command** | `mvn test && mvn verify && cd mock-board-ui && npm test && npm run test:e2e && cd .. && scripts/phase06-smoke-playwright-cli.ps1` |
| **Estimated runtime** | backend ~130s + frontend unit ~50s + e2e/smoke ~120s (environment dependent) |

---

## Sampling Rate

- **After each task commit:** focused backend/frontend tests for touched scope
- **After each wave:** `mvn test` + `cd mock-board-ui && npm test`
- **Before `/gsd-verify-work 6`:** all D-35 commands green (no exceptions)
- **Max feedback latency target:** 120 seconds for focused checks

---

## Requirement & Decision Coverage Map

| ID | Requirement / Decision | Test Type | Automated Command | Primary Evidence File | File Exists | Status |
|----|-------------------------|-----------|-------------------|-----------------------|-------------|--------|
| FAULT-01 | Per-branch fixed delay returns after configured wait | integration | `mvn verify -Dit.test=FaultDispatchIT#*Delay*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ⬜ planned | ⬜ pending |
| FAULT-02 | Branch custom error status/body returned as configured | integration | `mvn verify -Dit.test=FaultDispatchIT#*Error*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ⬜ planned | ⬜ pending |
| FAULT-03 | Delay path does not block service thread path under concurrency | integration | `mvn verify -Dit.test=FaultDispatchIT#*Concurrent*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ⬜ planned | ⬜ pending |
| D-19 / D-21 | `delayMs` nullable; valid range 1..60000; invalid blocked | unit + api | `mvn test -Dtest=DelaySchedulerTest,MockEndpointApiTest` | `src/test/java/com/mockboard/admin/MockEndpointApiTest.java` | ⬜ planned | ⬜ pending |
| D-27 | No blocking sleep on request thread, async scheduler contract | unit | `mvn test -Dtest=DelaySchedulerTest#*NonBlock*` | `src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java` | ⬜ planned | ⬜ pending |
| D-30 / D-34 | Saturation returns fixed 503 flat error JSON | unit + integration | `mvn test -Dtest=DelaySchedulerTest#*Saturated* && mvn verify -Dit.test=FaultDispatchIT#*Saturated*` | `src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java` | ⬜ planned | ⬜ pending |
| D-33 | Save delay config live-reloads next request without restart | integration | `mvn verify -Dit.test=FaultDispatchIT#*LiveReload*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ⬜ planned | ⬜ pending |
| D-05 / D-14 | Delay then template failure -> 500; delay+500 overlay works | integration | `mvn verify -Dit.test=FaultDispatchIT#*Template* && mvn verify -Dit.test=FaultDispatchIT#*Overlay*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ⬜ planned | ⬜ pending |
| D-39 | Drawer delay input/presets/clear/validation/tag/copy inheritance | component | `cd mock-board-ui && npm test -- EndpointDrawer.test.tsx` | `mock-board-ui/src/components/__tests__/EndpointDrawer.test.tsx` | ⬜ planned | ⬜ pending |
| D-40 | E2E faults journeys (delay, 500, overlay, edit echo) | e2e | `cd mock-board-ui && npm run test:e2e -- e2e/faults.spec.ts` | `mock-board-ui/e2e/faults.spec.ts` | ⬜ planned | ⬜ pending |
| D-41 | playwright-cli smoke script covers >=3 equivalent journeys | smoke | `scripts/phase06-smoke-playwright-cli.ps1` / `.sh` | `scripts/phase06-smoke-playwright-cli.ps1` | ⬜ planned | ⬜ pending |
| D-35 / D-42 | Phase closure only when full automated gate passes | gate | `mvn test && mvn verify && cd mock-board-ui && npm test && npm run test:e2e && cd .. && scripts/phase06-smoke-playwright-cli.ps1` | `.planning/phases/06-fault-injection/06-VALIDATION.md` | ✅ current | ⬜ pending |
| D-43 | Validation matrix maintained during execution | process | `test -f .planning/phases/06-fault-injection/06-VALIDATION.md` | `.planning/phases/06-fault-injection/06-VALIDATION.md` | ✅ current | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/main/java/com/mockboard/dispatch/DelayScheduler.java`
- [ ] `src/main/java/com/mockboard/domain/MockConfig.java` update for `delayMs`
- [ ] `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` async delay path
- [ ] `src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java`
- [ ] `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java`
- [ ] `mock-board-ui/src/components/EndpointDrawer.tsx` delay controls/tag
- [ ] `mock-board-ui/src/components/__tests__/EndpointDrawer.test.tsx`
- [ ] `mock-board-ui/e2e/faults.spec.ts`
- [ ] `scripts/phase06-smoke-playwright-cli.ps1`
- [ ] `scripts/phase06-smoke-playwright-cli.sh`

---

## Manual-Only Verifications

| Behavior | Decision | Why Manual | Test Instructions |
|----------|----------|------------|-------------------|
| Delay tag orange visual harmony with existing tags | D-26 | Pure visual polish | Human UI-SPEC sign-off only; no behavior assertions here |

---

## Validation Sign-Off

- [x] FAULT-01 / FAULT-02 / FAULT-03 mapped to automated commands
- [x] D-35 gate commands explicitly listed
- [x] D-39 / D-40 / D-41 frontend and smoke coverage listed
- [x] D-43 artifact maintained in phase directory
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
