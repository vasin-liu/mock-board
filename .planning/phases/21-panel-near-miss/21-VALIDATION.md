---
phase: 21
slug: panel-near-miss
status: draft
nyquist_compliant: false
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
| **Quick run command** | `mvn -q "-Dtest=NearMissDiagnosticsTest,BodyMatcherTest,TryMatchServiceTest,BranchSelectorTest" test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` |
| **Full suite command** | `mvn -q -Dfrontend.skip=true test` && `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~60–180s quick; longer full |

---

## Sampling Rate

- **After every task commit:** scoped surefire + Vitest if UI touched
- **After every plan wave:** backend unit suite (frontend.skip) + TryMatchPanel Vitest
- **Before phase verify:** same green
- **Max feedback latency:** ~60s quick path

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 21-00-01 | 00 | 0 | NEAR-* | — | Wave 0 stubs | unit/Vitest scaffold | NearMissDiagnosticsTest stubs | ❌ W0 | ⬜ pending |
| 21-01-01 | 01 | 1 | NEAR-02/04 | T-21-01 | Diagnose parity with matches() | unit | BodyMatcherTest + Q/H | ⚠️ | ⬜ pending |
| 21-02-01 | 02 | 2 | NEAR-01/03/04 | T-21-02 | K=5; no BranchSelector change; evaluate-only | unit | NearMissDiagnosticsTest + TryMatchServiceTest | ❌ W0 | ⬜ pending |
| 21-03-01 | 03 | 3 | NEAR-01/02 | T-21-03 | Panel list + Chinese copy | Vitest | TryMatchPanel.test.tsx | ⚠️ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `NearMissDiagnosticsTest.java` — K-cap, ranking, winner exclusion
- [ ] Extend `BodyMatcherTest` — diagnoseJsonAssert parity
- [ ] Extend Query/Header matcher tests — failedRules parity
- [ ] Extend `TryMatchServiceTest` — nearMisses hit/miss ≤5
- [ ] Extend `TryMatchPanel.test.tsx` — list + Chinese title / 组间或
- [ ] Extend `tryMatch.ts` types

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Call Logs has no near-miss UI | NEAR-03 | Negative UI | Grep CallLogsPage for nearMiss — expect none |

---

## Validation Sign-Off

- [ ] All tasks have automated verify or Wave 0 deps
- [ ] Sampling continuity OK
- [ ] Wave 0 covers MISSING refs
- [ ] No watch-mode flags
- [ ] `nyquist_compliant: true` after plans land

**Approval:** pending
