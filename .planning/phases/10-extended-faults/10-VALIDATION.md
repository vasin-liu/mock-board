---
phase: 10
slug: extended-faults
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-19
---

# Phase 10 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + Spring Boot Test (Surefire/Failsafe); Vitest + RTL; Playwright |
| **Config file** | `pom.xml` surefire/failsafe; `mock-board-ui/vitest.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `./build.ps1 -q -Dtest=Malformed*,Fault* test` + `cd mock-board-ui && npm test -- EndpointDrawer` |
| **Full suite command** | `./build.ps1 verify` + `cd mock-board-ui && npm test && npm run test:e2e` |
| **Estimated runtime** | ~120 seconds |

---

## Sampling Rate

- **After every task commit:** Focused `-Dtest=Malformed*,ExtendedFault*,Fault*` / `npm test -- EndpointDrawer`
- **After every plan wave:** `./build.ps1 test` + `npm test`
- **Before `/gsd-verify-work`:** Full suite must be green (`mvn verify` + Playwright faults specs)
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 10-01-01 | 01 | 1 | FAULT-04/D-04 | — | Invalid fault combos rejected on save | api | `./build.ps1 -q -Dtest=MockEndpointApiTest test` | ❌ W0 | ⬜ pending |
| 10-01-02 | 01 | 1 | FAULT-04/05/06 | T-10-01 | Flat fields + all ResponseBranch/IndexedBranch call sites compile | unit | `./build.ps1 -q test` | ❌ W0 | ⬜ pending |
| 10-02-01 | 02 | 2 | FAULT-06 | — | Malformed byte rules stable | unit | `./build.ps1 -q -Dtest=MalformedResponseFactoryTest test` | ❌ W0 | ⬜ pending |
| 10-02-02 | 02 | 2 | FAULT-04/05 | — | close vs RST distinguishable | unit/IT | Tomcat fault helper + IT | ❌ W0 | ⬜ pending |
| 10-03-01 | 03 | 3 | FAULT-04 | — | gateway → 504 + flat JSON | integration | `./build.ps1 -q -Dit.test=*Fault*IT verify` | ❌ W0 | ⬜ pending |
| 10-03-02 | 03 | 3 | FAULT-05/D-08 | — | RST / close observable & distinct | integration | Extended fault IT | ❌ W0 | ⬜ pending |
| 10-03-03 | 03 | 3 | FAULT-06/D-10 | — | Raw body corrupted; no template/script | integration | Extended fault IT | ❌ W0 | ⬜ pending |
| 10-04-01 | 04 | 4 | FAULT-07/D-13 | — | Saturation still 503 | integration | Delay pool saturation IT | ❌ W0 | ⬜ pending |
| 10-04-02 | 04 | 4 | D-18 LIVE-01 | — | PUT faultMode → next call changes | integration | Live reload IT | ❌ W0 | ⬜ pending |
| 10-05-01 | 05 | 2 | FAULT-08 | — | Select/Alert/Tag/help + copy inherit (primary fast UI feedback) | component | `npm test -- EndpointDrawer` | ❌ W0 | ⬜ pending |
| 10-06-01 | 06 | 5 | FAULT-04..08 | — | UI → observable extended fault (Playwright journey; Vitest is 10-05) | e2e | `npm run test:e2e -- faults` | ❌ W0 | ⬜ pending |
| 10-06-02 | 06 | 5 | Success #6 | — | ≥2 extended faults green + Phase 6 regression | gate | `./build.ps1 verify && npm test && npm run test:e2e` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Wave alignment (frontmatter): 10-01 w1 · 10-02+10-05 w2 (parallel after 10-01) · 10-03 w3 · 10-04 w4 · 10-06 w5 (depends 10-03+10-04+10-05).*

---

## Wave 0 Requirements

- [ ] `ResponseBranch` + enums `faultMode` / `timeoutStyle` / `malformedPreset`
- [ ] `IndexedBranch` / `MatchResult` / `RouteRegistry` pass-through of fault fields + raw body
- [ ] `BranchConfigValidator` cross-field rules + `MockEndpointApiTest` rejects
- [ ] `MalformedResponseFactory` + unit tests (byte rules)
- [ ] Tomcat close vs RST helper + IT on mock port
- [ ] `ExtendedFaultExecutor` + `MockDispatchFilter` async gate (`faultMode != null`)
- [ ] Call-log minimal status/summary for abort paths
- [ ] `EndpointDrawer` Select/Alert/Tags/help + Vitest
- [ ] `e2e/faults.spec.ts` extended journey (prefer gateway 504)
- [ ] OpenAPI `@Schema` examples on new fields

*Existing Phase 6 DelayScheduler / FaultDispatchIT / EndpointDrawer delay UI cover the bulkhead baseline — extend, do not replace.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Chinese help copy readability | FAULT-08 | Copy tone/UX judgment | Open branch editor; switch fault types; confirm 1–2 sentence help matches behavior |
| RST vs close in browser DevTools | FAULT-04/05 | Browser networking UX varies | Optional: curl/raw socket IT is automated; browser check is optional smoke |

*Automated coverage is the gate; manual rows are UX sign-off only.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
