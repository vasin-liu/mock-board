---
phase: 21
slug: panel-near-miss
status: ready
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-05
---

# Phase 21 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter via `spring-boot-starter-test`; Vitest + RTL |
| **Config file** | `pom.xml`; `mock-board-ui/package.json` / vitest |
| **Quick run command** | `mvn -q "-Dtest=NearMissDiagnosticsTest,BodyMatcherTest,QueryMatcherTest,HeaderMatcherTest,TryMatchServiceTest,BranchSelectorTest" test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` |
| **Full suite command** | `mvn -q -Dfrontend.skip=true test` && `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~60–180s quick; longer full |

---

## Sampling Rate

- **After every task commit:** scoped surefire + Vitest if UI touched
- **After every plan wave:** backend unit suite (`frontend.skip`) + TryMatchPanel Vitest
- **Before phase verify:** same green
- **Max feedback latency:** ~60s quick path

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 21-00-01 | 00 | 0 | NEAR-* | T-21-00 | Wave 0 stubs; no dispatch wire | unit scaffold | `mvn -q "-Dtest=NearMissDiagnosticsTest,BodyMatcherTest,QueryMatcherTest,HeaderMatcherTest,BranchSelectorTest" test` | ❌ W0 | ⬜ pending |
| 21-00-02 | 00 | 0 | NEAR-01/02 | T-21-00 | Service/panel skip stubs | unit + Vitest | `mvn -q -Dtest=TryMatchServiceTest test` && vitest TryMatchPanel | ⚠️ | ⬜ pending |
| 21-01-01 | 01 | 1 | NEAR-02/04 | T-21-01 | Query failedRules parity | unit | `mvn -q -Dtest=QueryMatcherTest,BranchSelectorTest test` | ⚠️ | ⬜ pending |
| 21-01-02 | 01 | 1 | NEAR-02/04 | T-21-01 | Header failedRules parity | unit | `mvn -q -Dtest=HeaderMatcherTest,QueryMatcherTest,BranchSelectorTest test` | ⚠️ | ⬜ pending |
| 21-02-01 | 02 | 1 | NEAR-02/04 | T-21-02/03 | diagnoseJsonAssert + OR copy | unit | `mvn -q -Dtest=BodyMatcherTest,BranchSelectorTest test` | ⚠️ | ⬜ pending |
| 21-02-02 | 02 | 1 | NEAR-02 | T-21-02 | Non-assert body diagnose objects | unit | `mvn -q -Dtest=BodyMatcherTest test` | ⚠️ | ⬜ pending |
| 21-03-01 | 03 | 2 | NEAR-01/04 | T-21-04 | DTO nearMisses additive | unit | `mvn -q -Dtest=TryMatchServiceTest,TryMatchApiTest test` | ⚠️ | ⬜ pending |
| 21-03-02 | 03 | 2 | NEAR-01/04 | T-21-04/05 | Ranking K + winner exclusion | unit | `mvn -q "-Dtest=NearMissDiagnosticsTest,BranchSelectorTest,…" test` | ❌ W0 | ⬜ pending |
| 21-04-01 | 04 | 3 | NEAR-01/03/04 | T-21-06/07 | Evaluate-only wire; K yml | unit | `mvn -q "-Dtest=TryMatchServiceTest,NearMissDiagnosticsTest,BranchSelectorTest" test` | ⚠️ | ⬜ pending |
| 21-04-02 | 04 | 3 | NEAR-03 | T-21-06 | API nearMisses; no CallLogs/dispatch | unit/API | `mvn -q -Dtest=TryMatchApiTest,TryMatchServiceTest test` | ⚠️ | ⬜ pending |
| 21-05-01 | 05 | 4 | NEAR-01 | — | tryMatch.ts types | tsc | `cd mock-board-ui && npx tsc --noEmit -p tsconfig.json` | ⚠️ | ⬜ pending |
| 21-05-02 | 05 | 4 | NEAR-01/02/03 | T-21-08/09 | Panel List + Chinese; hide distance | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky / extend existing*

---

## Wave 0 Requirements

- [ ] `NearMissDiagnosticsTest.java` — K-cap, ranking, winner exclusion, live miss empty, boolean-winner golden (`@Disabled` until 21-03)
- [ ] Extend `BodyMatcherTest` — diagnoseJsonAssert parity stubs
- [ ] Extend `QueryMatcherTest` / `HeaderMatcherTest` — failedRules parity stubs
- [ ] Extend `TryMatchServiceTest` — nearMisses hit/miss ≤5 stubs
- [ ] Extend `TryMatchPanel.test.tsx` — list + Chinese title / 组间或 / omit / hide distance (`describe.skip` until 21-05)
- [ ] Framework install: none

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Call Logs has no near-miss UI | NEAR-03 | Negative UI surface | Search CallLogsPage for near-miss identifiers — expect none |

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 deps
- [x] Sampling continuity OK
- [x] Wave 0 covers MISSING refs from RESEARCH
- [x] No watch-mode flags
- [x] `nyquist_compliant: true` after plans land

**Approval:** plans mapped 2026-08-05
