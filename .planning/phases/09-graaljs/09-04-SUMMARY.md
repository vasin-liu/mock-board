---
phase: 09-graaljs
plan: 04
subsystem: dispatch
tags: [graaljs, script, dispatch, validation, integration-test]

requires: [09-03, 09-05]
provides:
  - BranchConfigValidator save-time script validateCompile (D-19)
  - RouteRegistry dual template+script cache invalidation (D-35)
  - ScriptDispatchIT full mock-plane journeys (DYN-03/05/06)
  - MockEndpointApiTest dangerous/invalid script rejection
affects: [09-06, 09-07]

tech-stack:
  added: []
  patterns:
    - "SCRIPT bodyMode save blocked via ScriptStaticScanner + validateCompile"
    - "Script failures attributed with renderFailureKind=script in call logs"

key-files:
  created:
    - src/test/java/com/mockboard/dispatch/ScriptDispatchIT.java
  modified:
    - src/main/java/com/mockboard/admin/BranchConfigValidator.java
    - src/main/java/com/mockboard/engine/routing/RouteRegistry.java
    - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java

key-decisions:
  - "Dispatch pipeline + BodyMode.SCRIPT landed in 09-03; 09-04 completes validation, invalidation, and journey ITs"
  - "GlobalExceptionHandler distinguishes script vs template syntax errors in ProblemDetail title"

patterns-established:
  - "ScriptDispatchIT mirrors BranchDispatchIT patterns with 10s Graal timeout for IT"

requirements-completed: [DYN-03, DYN-04, DYN-05, DYN-06]

coverage:
  - id: D1
    description: "Script echo context, status override, live reload on mock plane"
    requirement: DYN-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/dispatch/ScriptDispatchIT.java"
        status: pass
    human_judgment: false
  - id: D2
    description: "Dangerous script rejected at save with branchId"
    requirement: DYN-04
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/MockEndpointApiTest.java"
        status: pass
    human_judgment: false
  - id: D3
    description: "Runtime script failure writes dynamicRenderFailed script kind to logs"
    requirement: DYN-06
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/dispatch/ScriptDispatchIT.java#runtimeErrorWritesLogWithScriptFailureKind"
        status: pass
    human_judgment: false

duration: 30min
completed: 2026-07-08
---

# Plan 09-04 Summary: Dispatch Integration

## What was built

End-to-end script mode on the mock dispatch plane with admin validation and diagnostic logging.

- **BranchConfigValidator** — `validateCompile` for `BodyMode.SCRIPT` branches at save time (D-19).
- **RouteRegistry** — `scriptRenderService.invalidateForEndpoints` on rebuild alongside template invalidation (D-35).
- **GlobalExceptionHandler** — script vs template syntax error titles in ProblemDetail.
- **MockEndpointApiTest** — `rejectsDangerousScript`, `rejectsInvalidScriptSyntax`, script round-trip.
- **ScriptDispatchIT** — echo context (query/header/body/urlParams), status override, live reload, runtime error + log attribution.

## Deviations

1. **Task 1 pre-landed in 09-03** — `BodyMode.SCRIPT` and `MockDispatchFilter` script path were required for `ScriptSandboxIT`; 09-04 completes validation/invalidation/IT scope.
2. **IT timeout 10s** — same Graal cold-start accommodation as `ScriptSandboxIT`.

## Verification

```
mvn test → PASS
mvn -Dit.test=ScriptDispatchIT,BranchDispatchIT,MockEndpointApiTest failsafe:integration-test → PASS
```

## Self-Check: PASSED
