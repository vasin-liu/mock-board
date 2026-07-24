---
phase: 6
slug: fault-injection
status: gate-passed
nyquist_compliant: true
wave_0_complete: true
created: 2026-06-30
gate_run: 2026-06-30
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
| **Full suite command** | `mvn test && mvn verify && cd mock-board-ui && npm test && npm run test:e2e && cd .. && scripts/phase06-smoke-playwright-cli.ps1` (Windows) or `scripts/phase06-smoke-playwright-cli.sh` (Unix) |
| **Estimated runtime** | backend ~190s + frontend unit ~95s + e2e/smoke ~120s (environment dependent) |

---

## D-35 Gate Results (2026-06-30)

| # | Command | Exit | Notes |
|---|---------|------|-------|
| 1 | `mvn test` | ✅ 0 | Surefire unit suite |
| 2 | `mvn verify` | ✅ 0 | Failsafe IT including `FaultDispatchIT`, `FaultDispatchSaturatedIT` |
| 3 | `cd mock-board-ui && npm test` | ✅ 0 | 39 Vitest tests |
| 4 | `cd mock-board-ui && npm run test:e2e -- e2e/faults.spec.ts` | ✅ 0 | 4/4 D-40 journeys |
| 5 | `scripts/phase06-smoke-playwright-cli.ps1` | ✅ 0 | delay / error / overlay journeys (Windows) |

**Blockers:** none

---

## Requirement & Decision Coverage Map (D-01–D-43)

| ID | Requirement / Decision | Test Type | Automated Command | Primary Evidence File | File Exists | Status |
|----|-------------------------|-----------|-------------------|-----------------------|-------------|--------|
| FAULT-01 | Per-branch fixed delay returns after configured wait | integration | `mvn verify -Dit.test=FaultDispatchIT#fixedDelay*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ✅ | ✅ |
| FAULT-02 | Branch custom error status/body returned as configured | integration | `mvn verify -Dit.test=FaultDispatchIT#status500*` | `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` | ✅ | ✅ |
| FAULT-03 | Delay path does not block service thread path under concurrency | integration + unit | `mvn verify -Dit.test=FaultDispatchIT#concurrent*` + `mvn test -Dtest=DelaySchedulerTest#enqueueDoesNotBlock*` | `FaultDispatchIT.java`, `DelaySchedulerTest.java` | ✅ | ✅ |
| D-01 | Delay before template render (`{{now}}` post-wait) | integration | `mvn verify -Dit.test=FaultDispatchIT#delayBeforeTemplateNow*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-02 | Delay starts after body read / match complete | integration | `mvn verify -Dit.test=FaultDispatchIT#fixedDelay*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-03 | Global/catchall fallback paths have no branch delay | integration | `mvn verify -Dit.test=FaultDispatchIT#globalFallback*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-04 | `delayMs` omitted or null (no explicit 0) | unit + api | `mvn test -Dtest=MockEndpointApiTest#*delayNull*` | `MockEndpointApiTest.java` | ✅ | ✅ |
| D-05 | Template failure after delay → HTTP 500 JSON | integration | `mvn verify -Dit.test=FaultDispatchIT#delayedTemplateRenderFailure*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-06 | Client disconnect cancels delayed work | unit | `mvn test -Dtest=DelaySchedulerTest#cancelOnAbort*` | `DelaySchedulerTest.java` | ✅ | ✅ |
| D-07 | No separate fault mode; reuse status/body/headers | integration + e2e | `mvn verify -Dit.test=FaultDispatchIT#status500*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-08 | No separate fault Tag; status Tag only | component | `cd mock-board-ui && npm test -- EndpointDrawer.test.tsx` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-09 | Error response body optional (204/empty) | integration | Phase 4 `BranchDispatchIT` regression via `mvn verify` | `BranchDispatchIT.java` | ✅ | ✅ |
| D-10 | Error inherits branch `bodyMode` | integration | `mvn verify -Dit.test=FaultDispatchIT#delayedTemplate*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-11 | Reason-Phrase container-generated (informational) | N/A | — | — | — | N/A |
| D-12 | HTTP-layer errors only (no TCP reset) | scope | Deferred FAULT-04 | `06-CONTEXT.md` | ✅ | N/A |
| D-13 | `enabled=false` branch skips delay | integration | `mvn verify -Dit.test=FaultDispatchIT#disabledDelayed*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-14 | `delayMs` + non-2xx overlay | integration + e2e | `mvn verify -Dit.test=FaultDispatchIT#delayAndStatus500*` + `npm run test:e2e -- e2e/faults.spec.ts -g overlay` | `FaultDispatchIT.java`, `faults.spec.ts` | ✅ | ✅ |
| D-15 | No UI soft-warning for delay + 500 | component | `npm test -- EndpointDrawer.test.tsx -t "does not show warning"` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-16 | Default branch may combine delay + error | integration | `mvn verify -Dit.test=FaultDispatchIT#defaultBranchMayCombine*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-17 | Single integer `delayMs` per branch | unit + api | `mvn test -Dtest=MockEndpointApiTest` | `MockEndpointApiTest.java` | ✅ | ✅ |
| D-18 | Copy branch inherits `delayMs` | component | `npm test -- EndpointDrawer.test.tsx -t copyBranchInherits` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-19 | Field `responses[].delayMs` Integer 1–60000 | unit + api | `mvn test -Dtest=MockEndpointApiTest#*delay*` | `MockEndpointApiTest.java` | ✅ | ✅ |
| D-20 | GET omits/null; PUT may omit | component + api | `npm test -- EndpointDrawer.test.tsx -t omits delayMs` | `EndpointDrawer.test.tsx`, API tests | ✅ | ✅ |
| D-21 | Invalid delay blocked on save | unit + component | `mvn test -Dtest=MockEndpointApiTest#*delay*` + Vitest validation tests | `MockEndpointApiTest.java`, `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-22 | OpenAPI documents `delayMs` | api | `mvn test -Dtest=OpenApiAndProblemDetailTest` | `OpenApiAndProblemDetailTest.java` | ✅ | ✅ |
| D-23 | Delay control in branch 响应区 | component | `npm test -- EndpointDrawer.test.tsx -t renders delay field` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-24 | Presets 500/1000/3000 + clear | component | `npm test -- EndpointDrawer.test.tsx -t preset` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-25 | Label「响应延迟 (ms)」 | component | `npm test -- EndpointDrawer.test.tsx -t renders delay field` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-26 | Sidebar「延迟 Nms」Tag | component + manual visual | `npm test -- EndpointDrawer.test.tsx -t sidebar tag` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-27 | Async scheduler; no blocking sleep on request thread | unit | `mvn test -Dtest=DelaySchedulerTest#enqueueDoesNotBlock*` | `DelaySchedulerTest.java` | ✅ | ✅ |
| D-28 | Pool params in `application.yml` only | config | `src/main/resources/application.yml` review | `application.yml` | ✅ | ✅ |
| D-29 | Slot then bounded queue scheduling | unit | `mvn test -Dtest=DelaySchedulerTest#scheduleFires*` | `DelaySchedulerTest.java` | ✅ | ✅ |
| D-30 | Queue full → HTTP 503 flat JSON | unit + integration | `mvn test -Dtest=DelaySchedulerTest#saturated*` + `mvn verify -Dit.test=FaultDispatchSaturatedIT` | `DelaySchedulerTest.java`, `FaultDispatchSaturatedIT.java` | ✅ | ✅ |
| D-31 | Disconnect cancels queued work | unit | `mvn test -Dtest=DelaySchedulerTest#cancelOnAbort*` | `DelaySchedulerTest.java` | ✅ | ✅ |
| D-32 | Saturation UI optional (informational) | N/A | Actuator deferred | `06-CONTEXT.md` | ✅ | N/A |
| D-33 | Save `delayMs` → `registry.rebuild()` live | integration | `mvn verify -Dit.test=FaultDispatchIT#delayLiveReload*` | `FaultDispatchIT.java` | ✅ | ✅ |
| D-34 | Flat `error` JSON for 404/500/503 | unit + integration | `mvn test -Dtest=DelaySchedulerTest#saturated*` + IT 503/500 paths | `DelaySchedulerTest.java`, `FaultDispatchIT.java` | ✅ | ✅ |
| D-35 | Phase gate: five commands exit 0 | gate | See **D-35 Gate Results** above | `06-VALIDATION.md` | ✅ | ✅ |
| D-36 | Same-PR automated tests for new behavior | process | This plan + `.cursor/rules/automated-testing.mdc` | `06-04-PLAN.md` | ✅ | ✅ |
| D-37 | Backend unit: validation, scheduler, 503 JSON | unit | `mvn test -Dtest=DelaySchedulerTest,MockEndpointApiTest` | `DelaySchedulerTest.java`, `MockEndpointApiTest.java` | ✅ | ✅ |
| D-38 | Backend IT: FAULT-01/02/03, overlay, live, template fail | integration | `mvn verify -Dit.test=FaultDispatchIT,FaultDispatchSaturatedIT` | `FaultDispatchIT.java`, `FaultDispatchSaturatedIT.java` | ✅ | ✅ |
| D-39 | Vitest: delay input/presets/clear/tag/copy | component | `cd mock-board-ui && npm test -- EndpointDrawer.test.tsx` | `EndpointDrawer.test.tsx` | ✅ | ✅ |
| D-40 | Playwright: delay, 500, overlay, edit echo | e2e | `cd mock-board-ui && npm run test:e2e -- e2e/faults.spec.ts` | `mock-board-ui/e2e/faults.spec.ts` | ✅ | ✅ |
| D-41 | playwright-cli smoke ≥3 journeys + exit code | smoke | `scripts/phase06-smoke-playwright-cli.ps1` / `.sh` | `scripts/phase06-smoke-playwright-cli.ps1` | ✅ | ✅ |
| D-42 | UAT gated on D-35 automation, not manual-only | gate | D-35 table | `06-VALIDATION.md` | ✅ | ✅ |
| D-43 | Validation matrix maintained | process | `test -f .planning/phases/06-fault-injection/06-VALIDATION.md` | `06-VALIDATION.md` | ✅ | ✅ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky · N/A informational*

---

## Wave 0 Requirements

- [x] `src/main/java/com/mockboard/dispatch/DelayScheduler.java`
- [x] `src/main/java/com/mockboard/domain/MockConfig.java` update for `delayMs`
- [x] `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` async delay path
- [x] `src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java`
- [x] `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java`
- [x] `mock-board-ui/src/components/EndpointDrawer.tsx` delay controls/tag
- [x] `mock-board-ui/src/components/__tests__/EndpointDrawer.test.tsx`
- [x] `mock-board-ui/e2e/faults.spec.ts`
- [x] `scripts/phase06-smoke-playwright-cli.ps1`
- [x] `scripts/phase06-smoke-playwright-cli.sh`

---

## Manual-Only Verifications

| Behavior | Decision | Why Manual | Test Instructions |
|----------|----------|------------|-------------------|
| Delay tag orange visual harmony with existing tags | D-26 | Pure visual polish | Human UI-SPEC sign-off only; no behavior assertions here |

---

## Validation Sign-Off

- [x] FAULT-01 / FAULT-02 / FAULT-03 mapped to automated commands
- [x] D-35 gate commands explicitly listed and executed green (2026-06-30)
- [x] D-39 / D-40 / D-41 frontend and smoke coverage listed
- [x] D-43 artifact maintained with D-01–D-43 rows
- [x] `nyquist_compliant: true` set in frontmatter
- [x] `wave_0_complete: true`

**Approval:** gate-passed 2026-06-30
