---
phase: 10-extended-faults
verified: 2026-07-28T07:30:00Z
status: passed
score: 6/6 must-haves verified
behavior_unverified: 0
overrides_applied: 0
gaps: []
requirements:
  FAULT-04: passed
  FAULT-05: passed
  FAULT-06: passed
  FAULT-07: passed
  FAULT-08: passed
plans_completed: 6/6
gate:
  extended_fault_it: passed
  saturated_it: passed
  fault_dispatch_regression: passed
  uat: passed
human_verification:

  - test: "Chinese help copy readability when switching 故障类型"
    expected: "1–2 sentence help under Select matches selected mode behavior; Tag hues readable"
    why_human: "10-VALIDATION.md Manual-Only — copy tone / visual Tag color are UI-SPEC sign-off, not automated gate"

  - test: "Optional: RST vs close feel in browser DevTools"
    expected: "Browser networking UX may differ; curl/raw socket IT remains source of truth"
    why_human: "Optional smoke — ExtendedFaultDispatchIT already distinguishes close≠RST (D-08)"
---

# Phase 10: 扩展故障注入 Verification Report

**Phase Goal:** 在现有延迟/错误码基础上，支持超时断连、连接重置、畸形响应等高级故障模式，且异步调度不阻塞。
**Verified:** 2026-07-28 (retroactive close — UAT complete 2026-07-23; formal VERIFICATION.md was missing)
**Status:** passed
**Re-verification:** Yes — focused Failsafe re-run this session after milestone audit flagged missing report

## Goal Achievement

### ROADMAP Success Criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | 用户可为分支配置超时类故障（延迟后断连或网关超时响应） | ✓ VERIFIED | `faultMode=timeout` + `timeoutStyle` close/gateway; `ExtendedFaultDispatchIT` gateway 504; `e2e/faults.spec.ts` @extended; UAT tests 3–4 |
| 2 | 用户可配置连接重置类故障，客户端观察到 RST/异常断开 | ✓ VERIFIED | `TomcatConnectionFaults` SO_LINGER RST; `ExtendedFaultDispatchIT` connection reset + close≠RST (D-08); UAT test 5 |
| 3 | 用户可选择畸形响应预设（截断 body、错误 CL、无效 JSON） | ✓ VERIFIED | `MalformedResponseFactory` + `ExtendedFaultDispatchIT` malformed presets; UAT test 6 |
| 4 | 扩展故障异步调度，压测下 mock 平面线程不被占满 | ✓ VERIFIED | `needsAsync = delayMs \|\| faultMode`; `FaultDispatchSaturatedIT` → 503 delay pool saturated; Phase 6 `FaultDispatchIT` still green |
| 5 | UI 展示故障类型选项及简要行为说明 | ✓ VERIFIED | `EndpointDrawer` Select/Alert/Tags/help; Vitest FAULT-08; UAT tests 1–2, 7–8 |
| 6 | 集成测试验证至少两种扩展故障的可观测行为 | ✓ VERIFIED | `ExtendedFaultDispatchIT` **6/6** this session (gateway, RST, close, malformed, LIVE-01); Playwright faults journey |

**Score:** 6/6 truths verified

### Requirement Traceability

| Requirement | Status | Evidence |
|-------------|--------|----------|
| FAULT-04 | ✓ passed | timeout + gateway/close; `ExtendedFaultExecutor`; IT + E2E + UAT 3–4, 9 |
| FAULT-05 | ✓ passed | connection_reset; Tomcat RST helper; IT + UAT 5 |
| FAULT-06 | ✓ passed | malformed presets; factory unit + IT + UAT 6 |
| FAULT-07 | ✓ passed | DelayScheduler async gate; `FaultDispatchSaturatedIT` **2/2** this session |
| FAULT-08 | ✓ passed | EndpointDrawer Select/Alert/Tags/help + Vitest; UAT 1–2, 7–8 |

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `MockConfig` fault enums + `ResponseBranch` fields | Flat faultMode model | ✓ EXISTS | faultMode / timeoutStyle / malformedPreset |
| `BranchConfigValidator` | Cross-field reject | ✓ EXISTS | timeout requires delay; preset rules |
| `ExtendedFaultExecutor` | Apply fault after delay | ✓ EXISTS | switch on faultMode |
| `MockDispatchFilter` async gate | faultMode → async | ✓ EXISTS | startAsync before schedule(0) |
| `EndpointDrawer` fault UI | Select + Alert + Tags | ✓ EXISTS | FAULT-08 |
| `e2e/faults.spec.ts` | UI→mock journey | ✓ EXISTS | @extended gateway 504 |
| `10-UAT.md` | Human UAT complete | ✓ COMPLETE | 10/10 pass (2026-07-23) |
| `10-SECURITY.md` | ASVS L1 | ✓ VERIFIED | threats_open: 0 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| Admin PUT faultMode | RouteRegistry | rebuild / LIVE-01 | ✓ WIRED | ExtendedFaultDispatchIT LIVE-01 reload |
| MatchResult.faultMode | ExtendedFaultExecutor | MockDispatchFilter async | ✓ WIRED | short-circuits SCRIPT/template when faultMode set |
| DelayScheduler saturation | 503 response | FaultDispatchSaturatedIT | ✓ WIRED | FAULT-07 bulkhead |
| EndpointDrawer | admin API JSON | omit-null fault fields | ✓ WIRED | Vitest + UAT |
| Extended fault call | call log summary | AttributionBuilder | ✓ WIRED | UAT test 10; 扩展故障 prefix |

## Automated Gate (this session)

| Command | Result |
|---------|--------|
| Failsafe `ExtendedFaultDispatchIT` | **PASS** Tests run: 6, Failures: 0 |
| Failsafe `FaultDispatchSaturatedIT` | **PASS** Tests run: 2, Failures: 0 |
| Failsafe `FaultDispatchIT` (Phase 6 regression) | **PASS** Tests run: 10, Failures: 0 |
| Historical (10-06-SUMMARY) `mvn verify` + Vitest + Playwright faults | PASS (235+73 / 71 / 5) recorded 2026-07-21 |

## Human Verification

| # | Test | Result |
|---|------|--------|
| UAT 1–10 | See `10-UAT.md` | **all pass** (2026-07-23) |
| Manual UI-SPEC Tag/help tone | **archived / accepted-with-rationale** (Phase 12.2) | Visual-only; interactive covered by automation — see Archive sign-off |

## Gaps

None identified against roadmap Success Criteria or FAULT-04..08.

### Archive sign-off (Phase 12.2) — FAULT-08 UI-SPEC · 2026-07-28

- **Interactive FAULT-08:** covered by `mock-board-ui/src/components/EndpointDrawer.test.tsx` (Select modes, Alert show/hide, help swap, sidebar Tags, delay validation, payload omit/include, copy inherit) and `mock-board-ui/e2e/faults.spec.ts` (UI → save → mock-plane gateway 504).
- **Human UAT:** tests 1–2, 7–8 passed 2026-07-23 (`10-UAT.md`).
- **Visual-only** Tag hue / spacing / Alert readability: **accepted for v2.0 archive** per project rule (pure visual style exempt from automated-testing.mdc). No live screenshot session required (D-06).
- Advisory debt for Manual Tag color / Chinese help readability is **closed** for milestone archive.

---

_Verified: 2026-07-28T07:30:00Z_  
_Verifier: Composer (gsd-verify-work / keep existing UAT)_  
_Archive sign-off: 2026-07-28 (Phase 12.2)_
