---
phase: 22
slug: confirmed-live-send
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-05
---

# Phase 22 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (`spring-boot-starter-test` surefire `*Test`); failsafe `*IT`; Vitest ^4.1.9 + RTL |
| **Config file** | `pom.xml` (surefire/failsafe); `mock-board-ui/package.json` `"test": "vitest run"` |
| **Quick run command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=TryMatchApiTest,TryMatchServiceTest,TryMatchLiveSenderTest" test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` |
| **Full suite command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q test` && `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~90–180 seconds (scoped); full suite longer |

---

## Sampling Rate

- **After every task commit:** Run scoped surefire for touched `*Test` + Vitest `TryMatchPanel.test.tsx` if UI touched (`--maxWorkers=1 --pool=threads`)
- **After every plan wave:** Run quick run command above
- **Before `/gsd-verify-work`:** Full suite must be green for try-match/live classes + Vitest panel file
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 22-xx | TBD | TBD | LIVE-01 | T-22-01 | Modal lists side effects; evaluate CTA unchanged | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ extend | ⬜ pending |
| 22-xx | TBD | TBD | LIVE-02 | T-22-01 / T-22-02 | confirm missing → 400; draft rejected; dirty disables CTA | HTTP IT + Vitest | scoped surefire + Vitest | ❌ W0 | ⬜ pending |
| 22-xx | TBD | TBD | LIVE-03 | T-22-02 | Loopback only; live writes request_log; branchId parity | HTTP IT + Unit | `TryMatchApiTest` / `TryMatchLiveSenderTest` | ❌ W0 | ⬜ pending |
| 22-xx | TBD | TBD | LIVE-04 | — | Evaluate zero new logs / no DelayScheduler | HTTP IT regression | `TryMatchApiTest#tryMatch_doesNotWriteRequestLog` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner must replace TBD task/plan IDs when PLAN.md files are written; keep requirement coverage.*

---

## Wave 0 Requirements

- [ ] `TryMatchLiveApiTest` or new methods on `TryMatchApiTest` — confirm 400, live log write, evaluate dry regression, parity branchId
- [ ] `TryMatchLiveSenderTest` — timeout cap, loopback host fixed, preview truncate
- [ ] `TryMatchPanel.test.tsx` cases — Modal copy, dirty disable, in-flight guard, evaluate CTA/title unchanged, no live fetch until Modal OK
- [ ] EndpointDrawer prop wiring test (or panel unit with `formDirty`/`endpointId` props) — create-mode disable

*Framework install: none — reuse existing. Wave 0 may ship as first-plan test stubs if TDD; otherwise implement with feature.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Soft requestLogId deep-link UX (if shipped) | LIVE-03 (discretion) | Async log flush race; optional P2 | After live send, open Call Logs and confirm row appears; deep-link optional |

*Primary LIVE behaviors are automated. Soft log deep-link is discretion/P2.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
