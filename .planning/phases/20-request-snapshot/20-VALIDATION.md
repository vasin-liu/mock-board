---
phase: 20
slug: request-snapshot
status: ready
nyquist_compliant: true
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
| **Quick run command** | `mvn -q -Dtest=RequestLogWriterTest,RequestSnapshotCaptureTest test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` |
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
| 20-00-01 | 00 | 0 | SNAP-* | T-20-00 | Wave 0 stubs; no class-level snapshot-on | unit/IT scaffold | `mvn -q -Dtest=RequestSnapshotCaptureTest test && mvn -q "-Dit.test=com.mockboard.admin.RequestLogIT$SnapshotCapture" verify` | ❌ W0 | ⬜ pending |
| 20-00-02 | 00 | 0 | SNAP-03 | — | Vitest skip-matrix + CallLogEvent inventory | Vitest scaffold | `npx vitest run TryMatchPanel/CallLogsPage --maxWorkers=1` | ⚠️ Partial | ⬜ pending |
| 20-01-01 | 01 | 1 | SNAP-01 | T-20-01 | V5 columns default present/truncated false | IT boot | `mvn -q -Dit.test=com.mockboard.admin.RequestLogIT verify` | ❌ W0 | ⬜ pending |
| 20-01-02 | 01 | 1 | SNAP-01 | T-20-03 | Entity + SeedCompleteness; residual PII accepted | unit + IT | `mvn -q -Dtest=RequestLogWriterTest test && mvn -q -Dit.test=com.mockboard.admin.RequestLogIT verify` | ❌ W0 | ⬜ pending |
| 20-02-01 | 02 | 1 | SNAP-02 | T-20-04 | RED capture unit assertions | unit | `mvn -q -Dtest=RequestSnapshotCaptureTest test` | ❌ W0 | ⬜ pending |
| 20-02-02 | 02 | 1 | SNAP-01/02 | T-20-04/05 | GREEN redact + UTF-8 byte truncate | unit | `mvn -q -Dtest=RequestSnapshotCaptureTest test` | ❌ W0 | ⬜ pending |
| 20-03-01 | 03 | 2 | SNAP-04 | T-20-07 | Config default off; CallLogEvent.snapshot | unit | `mvn -q -Dtest=RequestLogWriterTest test` | ❌ W0 | ⬜ pending |
| 20-03-02 | 03 | 2 | SNAP-01/02/04 | T-20-07/08/09 | finalizeLog + IT off/on/oversize/Auth | IT nested | `mvn -q "-Dit.test=com.mockboard.admin.RequestLogIT$SnapshotCapture" verify` | ❌ W0 | ⬜ pending |
| 20-04-01 | 04 | 3 | SNAP-03 | T-20-11 | List flags; completeness mapping | unit compile | `mvn -q -Dtest=RequestLogWriterTest test && mvn -q compile test-compile` | ❌ W0 | ⬜ pending |
| 20-04-02 | 04 | 3 | SNAP-01/03 | T-20-11/12 | GET detail + 404; list omits bodies | IT nested | `mvn -q "-Dit.test=com.mockboard.admin.RequestLogIT$SnapshotCapture" verify` | ❌ W0 | ⬜ pending |
| 20-05-01 | 05 | 4 | SNAP-03 | — | logs.ts getLog + types | tsc | `cd mock-board-ui && npx tsc --noEmit -p tsconfig.json` | ❌ W0 | ⬜ pending |
| 20-05-02 | 05 | 4 | SNAP-03 | T-20-14 | Seed Alert matrix BODY_* | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ Partial | ⬜ pending |
| 20-06-01 | 06 | 5 | SNAP-01/03 | T-20-17 | RED expand Vitest | Vitest | `npx vitest run src/components/CallLogsPage.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ Partial | ⬜ pending |
| 20-06-02 | 06 | 5 | SNAP-01 | T-20-18/19 | GREEN 请求快照 + 已截断 Tag; no Settings toggle | Vitest | `npx vitest run src/components/CallLogsPage.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ Partial | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `RequestSnapshotCaptureTest.java` — redact + UTF-8 truncate unit stubs (`@Disabled` until 20-02)
- [ ] Extend admin `RequestLogIT` — nested SnapshotCapture: off / on / oversize / Auth header
- [ ] `GET /api/logs/{id}` API test stubs (404 + detail payload) — enabled in 20-04
- [ ] Extend `TryMatchPanel.test.tsx` — `getLog` mock + BODY_FULL / BODY_PARTIAL / METHOD_PATH_ONLY matrix (`describe.skip` until 20-05)
- [ ] Extend `CallLogsPage.test.tsx` — truncation Tag + detail fetch on expand (skip until 20-06)
- [ ] Inventory all `new CallLogEvent(...)` fixtures for Wave 2 shape change

*Existing frameworks cover runners; feature-specific tests are Wave 0 gaps until 20-00 executes.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Operator enables snapshot via yml/env on a shared deploy | SNAP-04 | Deploy-profile ops, not product UI | Set `mock.logs.snapshot-enabled=true`, restart, call mock plane, confirm log detail has snapshot |

*All interactive UI behaviors above have automated Vitest coverage planned.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s for quick path
- [x] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** plans mapped 2026-08-04
