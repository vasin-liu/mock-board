---
phase: 25
slug: call-log-near-miss
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-12
---

# Phase 25 — Validation Strategy

> Per-phase validation contract. Update task IDs when PLAN.md files land; set `nyquist_compliant: true` after map is complete.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest + RTL (FE); JUnit Jupiter 6 + AssertJ (BE) |
| **Config file** | `mock-board-ui/package.json`; `pom.xml` surefire |
| **Quick run (FE)** | `cd mock-board-ui; npm test -- NearMissSection CallLogsPage TryMatchPanel` |
| **Quick run (BE)** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=NearMissDiagnosticsTest,TryMatchServiceTest,*NearMiss*Log*" test` |
| **Full suite** | FE green + `mvn -q verify` |
| **Estimated runtime** | ~60–120s quick; ~120–300s full |

---

## Sampling Rate

- **Per task:** targeted Vitest / surefire
- **Per wave:** CallLogs + NearMissSection + diagnose-from-log tests
- **Phase gate:** ROADMAP 3 success criteria true; BranchSelector golden untouched
- **Max feedback latency:** 120s quick subset

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 25-*-EXTRACT | TBD | 1 | LOGN-01 | — | Shared NearMissSection; TryMatch import | Vitest | NearMissSection + TryMatchPanel | ❌ W0 extract | ⬜ pending |
| 25-*-API | TBD | 2 | LOGN-02 | T-25-Sel | diagnose-from-log; no BranchSelector winner | unit/IT | *NearMiss*Log* / controller | ❌ W0 | ⬜ pending |
| 25-*-MULTI | TBD | 2 | LOGN-02 | — | Multipart summary → MultipartPartView | unit | reconstruct / diagnose test | ❌ W0 | ⬜ pending |
| 25-*-UI | TBD | 3 | LOGN-01 | — | CallLogs expand renders shared section | Vitest | CallLogsPage.test | ✅ extend | ⬜ pending |
| 25-*-HON | TBD | 3 | LOGN-03 | T-25-Lie | Honesty Alert absent/truncated/opaque | Vitest | CallLogsPage.test | ✅ extend | ⬜ pending |
| 25-*-NOPERS | TBD | 2 | LOGN-02 | — | No near-miss columns written | unit/schema | RequestLog entity / Flyway grep | ✅ assert | ⬜ pending |

*Planner replaces provisional IDs and sets `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [ ] Extract `NearMissSection` module + shared Vitest
- [ ] diagnose-from-log admin endpoint stub/tests
- [ ] Multipart summary reconstruction helper
- [ ] CallLogs honesty Alert testids
- [ ] Framework install: **none**

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual Alert placement in expand panel | LOGN-03 | Spacing | Expand log with truncated snapshot; Alert above near-miss list |

*Interactive fetch/render remains automated.*

---

## Validation Sign-Off

- [ ] All tasks have automated verify or Wave 0 deps
- [ ] Sampling continuity OK
- [ ] Wave 0 covers MISSING refs
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` after plans map

**Approval:** pending planner
