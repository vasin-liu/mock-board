---
phase: 09-graaljs
plan: 03
subsystem: engine
tags: [graaljs, sandbox, integration-test, security-gate]

requires: [09-02]
provides:
  - ScriptSandboxIT mandatory sandbox gate on mock dispatch stack (DYN-04)
  - ScriptContextIsolationTest per-request Context isolation proof (D-36)
  - BodyMode.SCRIPT enum + minimal MockDispatchFilter script path (IT prerequisite)
affects: [09-04, 09-05, 09-06]

tech-stack:
  added: []
  patterns:
    - "Failsafe IT matrix: happy path, infinite loop timeout, Java.type blocked, fetch blocked, concurrent bad+good"
    - "ScriptCompileException mapped to script execution failed 500 JSON on mock plane"

key-files:
  created:
    - src/test/java/com/mockboard/dispatch/ScriptSandboxIT.java
    - src/test/java/com/mockboard/engine/script/ScriptContextIsolationTest.java
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java

key-decisions:
  - "Pulled minimal script dispatch wiring forward from 09-04 so sandbox IT runs on real mock plane"
  - "IT uses mock.script.timeout-ms=10000 due to Graal interpreter-only cold start on stock JDK 21"
  - "ScriptCompileException caught in MockDispatchFilter alongside ScriptRenderException"

patterns-established:
  - "Sandbox gate blocks UI/dispatch merge until ScriptSandboxIT green"

requirements-completed: [DYN-04, DYN-06]

coverage:
  - id: S1
    description: "Attack matrix on mock plane returns 500 script execution failed"
    requirement: DYN-04
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/dispatch/ScriptSandboxIT.java"
        status: pass
    human_judgment: false
  - id: S2
    description: "Per-request Context does not leak guest globals (D-36)"
    requirement: DYN-06
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptContextIsolationTest.java"
        status: pass
    human_judgment: false

duration: 45min
completed: 2026-07-08
---

# Plan 09-03 Summary: Sandbox Integration Gate

## What was built

Mandatory GraalJS sandbox verification on the full Spring mock dispatch stack before UI or production merge.

- **ScriptSandboxIT** — attack matrix: happy path 200, infinite loop timeout 500, Java.type blocked 500, fetch blocked 500, concurrent bad+good scripts (plane stays healthy).
- **ScriptContextIsolationTest** — sequential executions do not share `globalThis` state across Context instances (D-36).
- **Minimal dispatch wiring** — `BodyMode.SCRIPT`, `MockDispatchFilter` script branch, `ScriptCompileException` error mapping (pulled from 09-04 scope so IT exercises real stack).

## Deviations

1. **Dispatch wiring ahead of 09-04** — Plan allowed adding `BodyMode.SCRIPT`; full `MockDispatchFilter` script path added here because IT requires end-to-end mock plane.
2. **IT timeout 10s** — Graal interpreter-only cold start exceeds 1s default on stock JDK 21; IT sets `mock.script.timeout-ms=10000` via `@DynamicPropertySource`.
3. **ScriptCompileException handler** — Static scan failures (e.g. `Java.type`) now return `script execution failed` JSON instead of Spring default 500.

## Verification

```
mvn -Dtest=ScriptContextIsolationTest test          → PASS
mvn -Dit.test=ScriptSandboxIT failsafe:integration-test → PASS (5 tests)
```

## Self-Check: PASSED
