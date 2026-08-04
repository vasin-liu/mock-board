---
phase: 20
slug: request-snapshot
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-04
---

# Phase 20 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter via `spring-boot-starter-test` + Maven Failsafe `*IT`; Vitest ^4.1.9 + RTL |
| **Config file** | `pom.xml` (surefire excludes `*IT`; failsafe includes `*IT`); `mock-board-ui/vitest.config.ts` (`maxWorkers=1`, `pool=threads`) |
| **Quick run command** | `mvn -q -Dtest=RequestLogWriterTest,RequestSnapshotCaptureTest test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` |
| **Full suite command** | `mvn -q verify` && `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~120–300 seconds full; ~30–60s quick |

---

## Sampling Rate

- **After every task commit:** Run quick unit + targeted Vitest file(s)
- **After every plan wave:** `mvn -q test` + relevant `*IT` + `vitest run` for touched components
- **Before `/gsd-verify-work`:** `mvn verify` + `npm test` must be green
- **Max feedback latency:** ~60 seconds for quick path

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 20-00-01 | 00 | 0 | SNAP-* | — | Wave 0 stubs / fixture blast radius | unit/IT scaffolding | extend RequestLogIT + CallLogEvent fixtures | ❌ W0 | ⬜ pending |
| 20-01-01 | 01 | 1 | SNAP-04 | T-20-01 | Default off → no body stored | IT | `mvn -q -Dit.test=*RequestLog*IT verify` (snapshot off case) | ❌ W0 | ⬜ pending |
| 20-01-02 | 01 | 1 | SNAP-01 | T-20-02 | Cap + truncated flag at persist | unit/IT | `RequestSnapshotCaptureTest` + IT oversize | ❌ W0 | ⬜ pending |
| 20-01-03 | 01 | 1 | SNAP-02 | T-20-03 | Auth/Cookie → `[REDACTED]` | IT | enable snapshot; assert no plaintext | ❌ W0 | ⬜ pending |
| 20-02-01 | 02 | 2 | SNAP-03 | T-20-04 | List flags only; GET detail full | IT/MockMvc | `GET /api/logs` vs `GET /api/logs/{id}` | ❌ W0 | ⬜ pending |
| 20-03-01 | 03 | 3 | SNAP-03 | T-20-05 | Seed fills form; Alert by completeness | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx` | ⚠️ Partial | ⬜ pending |
| 20-03-02 | 03 | 3 | SNAP-01 | — | Truncation Tag on Call Logs | Vitest | `npx vitest run src/components/CallLogsPage.test.tsx` | ⚠️ Partial | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `RequestSnapshotCaptureTest.java` — redact + UTF-8 truncate unit stubs
- [ ] Extend admin `RequestLogIT` — DynamicPropertySource: off / on / oversize / Auth header
- [ ] `GET /api/logs/{id}` API test stubs (404 + detail payload)
- [ ] Extend `TryMatchPanel.test.tsx` — `getLog` mock + BODY_FULL / BODY_PARTIAL / METHOD_PATH_ONLY matrix
- [ ] Extend `CallLogsPage.test.tsx` — truncation Tag + detail fetch on expand
- [ ] Update all `new CallLogEvent(...)` fixtures after record shape change

*Existing frameworks cover runners; feature-specific tests are Wave 0 gaps.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Operator enables snapshot via yml/env on a shared deploy | SNAP-04 | Deploy-profile ops, not product UI | Set `mock.logs.snapshot-enabled=true`, restart, call mock plane, confirm log detail has snapshot |

*All interactive UI behaviors above have automated Vitest coverage planned.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s for quick path
- [ ] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** pending
