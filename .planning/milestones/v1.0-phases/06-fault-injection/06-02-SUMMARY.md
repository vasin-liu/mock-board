---
phase: 06-fault-injection
plan: 02
subsystem: api
tags: [fault-injection, error-response, delay-overlay, regression]
requires:
  - phase: 06-fault-injection
    plan: 01
    provides: DelayScheduler async spine and delayMs field
provides:
  - FAULT-02 regression coverage for branch status/body/headers error injection
  - Delay + non-2xx overlay semantics locked (D-01, D-14, D-16)
  - Disabled-branch bypass and fallback no-delay assertions (D-03, D-13)
tech-stack:
  added: []
  patterns: [status/body/headers only — no fault* schema, delay-before-render ordering]
key-files:
  created: []
  modified:
    - src/test/java/com/mockboard/dispatch/FaultDispatchIT.java
requirements-completed: [FAULT-02]
completed: 2026-06-30
---

# Plan 06-02 Summary

**FAULT-02 regression slice: branch-configured HTTP errors, delay+error overlay, and template-failure sequencing verified on the async delay spine.**

## Accomplishments

- Extended `FaultDispatchIT` with seven regression tests covering FAULT-02 and overlay decisions from 06-CONTEXT (D-05, D-07–D-16, D-38)
- Confirmed existing `MockDispatchFilter` delayed path already preserves branch `statusCode` / `body` / `headers` after delay — no new fault schema or runtime changes required
- Asserted stored branch JSON has no `fault` field; 500 behavior uses only `statusCode` + `body` + `headers` (D-07)

## Tests added

| Test | Covers |
|------|--------|
| `status500UsesBranchStatusBodyAndHeadersWithoutFaultField` | FAULT-02 sync 500 + headers; GET config has no `fault` key |
| `delayAndStatus500OverlayWaitsThenReturnsConfiguredPayload` | D-14 delay + 500 overlay (elapsed + payload) |
| `delayBeforeTemplateNowReflectsPostDelayInstant` | D-01 `{{now}}` after delay, not at match time |
| `defaultBranchMayCombineDelayAndErrorStatus` | D-16 default branch delay + error status |
| `delayedTemplateRenderFailureReturnsTemplateErrorJson` | D-05/D-34 template failure after delay → flat 500 JSON |
| `disabledDelayedBranchBypassesToFallbackWithoutDelay` | D-13 disabled branch skips delay/error |
| `globalFallbackPathReturnsImmediatelyWithoutDelay` | D-03 fallback chain has no delay |

## Verification

```
mvn test -Dtest=DelaySchedulerTest          → exit 0
mvn verify -Dit.test=FaultDispatchIT,FaultDispatchSaturatedIT → exit 0
```

## Deviations

- No `MockDispatchFilter` or `BranchConfigValidator` changes — 06-01 async path already satisfied D-01/D-34/D-14 semantics; tests went green on first run (no RED→green production fix cycle needed)
- Frontend/UI out of scope per plan objective
