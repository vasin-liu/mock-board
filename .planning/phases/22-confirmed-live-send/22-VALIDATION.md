---
phase: 22
slug: confirmed-live-send
status: drafted
nyquist_compliant: true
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
| **Quick run command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=TryMatchApiTest,TryMatchServiceTest,TryMatchLiveSenderTest" test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx src/components/EndpointDrawer.test.tsx --maxWorkers=1 --pool=threads` |
| **Full suite command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q test` && `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~90–180 seconds (scoped); full suite longer |

---

## Sampling Rate

- **After every task commit:** Run scoped surefire for touched `*Test` + Vitest for touched panel/drawer tests (`--maxWorkers=1 --pool=threads`)
- **After every plan wave:** Run quick run command above
- **Before `/gsd-verify-work`:** Full suite must be green for try-match/live classes + Vitest panel + EndpointDrawer files
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 22-00-T1 | 22-00 | 0 | LIVE-02 / LIVE-03 / LIVE-04 | T-22-00 | Stub confirm/draft/timeout/loopback/parity + draft/scope→400 ApiTest | Unit + HTTP IT stubs | `mvn -q "-Dtest=TryMatchLiveSenderTest,TryMatchApiTest,TryMatchServiceTest" test` | ❌→scaffold | ⬜ pending |
| 22-00-T2 | 22-00 | 0 | LIVE-01 / LIVE-02 | T-22-00 | Stub Modal/dirty/in-flight/evaluate-lock Vitest | Vitest skip | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ extend | ⬜ pending |
| 22-01-T1 | 22-01 | 1 | LIVE-02 | T-22-01 / T-22-02 | Live DTOs separate; no draft/scope fields (compile + field-absence assert) | Compile + assert | compile + PowerShell DTO field check | ❌ | ⬜ pending |
| 22-01-T2 | 22-01 | 1 | LIVE-02 | T-22-01 / T-22-02 / T-22-03 | confirm + mandatory draft/scope reject + timeout clamp ≤30s | Unit | `mvn -q "-Dtest=TryMatchLiveSenderTest" test` | ❌→enable | ⬜ pending |
| 22-02-T1 | 22-02 | 2 | LIVE-03 | T-22-02 / T-22-04 / T-22-05 | Loopback 127.0.0.1 only; preview truncate | Unit | `mvn -q "-Dtest=TryMatchLiveSenderTest" test` | ❌→enable | ⬜ pending |
| 22-02-T2 | 22-02 | 2 | LIVE-02 / LIVE-03 / LIVE-04 | T-22-01 / T-22-02b / T-22-06 | confirm→400; draft/scope→400; live log; cheap delay/fault; evaluate dry; branchId parity | HTTP IT | `mvn -q "-Dtest=TryMatchApiTest,TryMatchLiveSenderTest,TryMatchServiceTest" test` | ⚠️ extend | ⬜ pending |
| 22-03-T1 | 22-03 | 3 | LIVE-01 | T-22-07 | postTryMatchLive admin path only; no mock-port URL assert | tsc + assert | tsc + PowerShell no-loopback URL check | ⚠️ extend | ⬜ pending |
| 22-03-T2 | 22-03 | 3 | LIVE-01 / LIVE-02 | T-22-01 / T-22-07 / T-22-08 | Modal side effects; dirty disable; in-flight; evaluate CTA lock | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ extend | ⬜ pending |
| 22-04-T1 | 22-04 | 4 | LIVE-02 | T-22-02 | EndpointDrawer formDirty → panel (EndpointDrawer.test.tsx required) | Vitest + tsc | `npx vitest run …EndpointDrawer.test.tsx …TryMatchPanel.test.tsx` + tsc | ⚠️ | ⬜ pending |
| 22-04-T2 | 22-04 | 4 | LIVE-01 / LIVE-03 | T-22-04 / T-22-09 | Live result 已保存配置 · mock 面; no P2 deep-link | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] Mapped: `TryMatchLiveSenderTest` + `TryMatchApiTest` stubs (incl. draft/scope→400, optional delay/fault) — plan 22-00 Task 1
- [x] Mapped: `TryMatchPanel.test.tsx` skip matrix — plan 22-00 Task 2
- [x] Mapped: `EndpointDrawer.test.tsx` formDirty wiring — plan 22-04 Task 1
- [ ] Execute Wave 0 to create/enable scaffold files (wave_0_complete after 22-00 SUMMARY)

*Framework install: none — reuse existing.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Soft requestLogId deep-link UX | LIVE-03 (deferred P2) | Out of scope v2.3 | N/A — deferred |
| Visual Modal spacing/color | LIVE-01 | Pure visual — UI-SPEC human sign-off | Open 试匹配 tab → 真发 → confirm Modal copy/layout |

*Primary LIVE behaviors are automated.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (via 22-00)
- [x] No watch-mode flags
- [x] Feedback latency < 180s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending planner → execute
