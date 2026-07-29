---
phase: 09-graaljs
plan: 01
subsystem: engine
tags: [graaljs, polyglot, sandbox, javascript, security]

requires: []
provides:
  - GraalJS 25.0.2 Maven dependencies (polyglot + js language pack)
  - ScriptHostAccess @Export-only HostAccess policy
  - GraalJsContextFactory deny-by-default per-request Context builder
  - ScriptStaticScanner save-time forbidden-pattern gate
  - ScriptCompileException for compile/scan failures
affects: [09-02, 09-03, 09-04, ScriptRenderService, BranchConfigValidator]

tech-stack:
  added: [org.graalvm.polyglot:polyglot:25.0.2, org.graalvm.polyglot:js:25.0.2]
  patterns:
    - "Per-request Graal Context with deny-by-default sandbox (D-36)"
    - "HostAccess.Export-only bridges; host class lookup disabled"
    - "Save-time regex static scan before Graal compile (D-19)"

key-files:
  created:
    - src/main/java/com/mockboard/engine/script/ScriptHostAccess.java
    - src/main/java/com/mockboard/engine/script/GraalJsContextFactory.java
    - src/main/java/com/mockboard/engine/script/ScriptStaticScanner.java
    - src/main/java/com/mockboard/engine/script/ScriptCompileException.java
    - src/test/java/com/mockboard/engine/script/GraalJsContextFactoryTest.java
    - src/test/java/com/mockboard/engine/script/ScriptStaticScannerTest.java
  modified:
    - pom.xml

key-decisions:
  - "IOAccess import uses org.graalvm.polyglot.io.IOAccess (GraalVM 25.x package move)"
  - "eval( pattern omitted from scanner to avoid false positives on legitimate scripts"
  - "Shared Engine singleton amortizes Truffle init; Context remains per-request (D-36)"

patterns-established:
  - "engine/script/ package for GraalJS sandbox primitives"
  - "ScriptCompileException mirrors TemplateCompileException shape for save-time errors"

requirements-completed: [DYN-04]

coverage:
  - id: D1
    description: "GraalJS 25.0.2 polyglot + js language pack on classpath"
    requirement: DYN-04
    verification:
      - kind: unit
        ref: "pom.xml org.graalvm.polyglot 25.0.2"
        status: pass
    human_judgment: false
  - id: D2
    description: "Deny-by-default GraalJsContextFactory blocks Java.type and suppresses console output"
    requirement: DYN-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/GraalJsContextFactoryTest.java"
        status: pass
    human_judgment: false
  - id: D3
    description: "ScriptStaticScanner rejects forbidden host-escape patterns at save-time scan"
    requirement: DYN-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptStaticScannerTest.java"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-07-08
status: complete
---

# Phase 9 Plan 1: GraalJS Foundation Summary

**GraalJS 25.0.2 on classpath with deny-by-default Context factory, @Export-only HostAccess policy, and save-time static pattern scanner**

## Performance

- **Duration:** 25 min
- **Started:** 2026-07-08T07:30:00+08:00
- **Completed:** 2026-07-08T07:55:00+08:00
- **Tasks:** 3
- **Files modified:** 7

## Accomplishments
- Added `org.graalvm.polyglot:polyglot` and `:js` 25.0.2 (explicit version, no JSR-223 scriptengine)
- Centralized `ScriptHostAccess.POLICY` allowing only `@HostAccess.Export` members
- Implemented `GraalJsContextFactory` with per-request sandboxed Context (no IO, no host class lookup, null stdout/stderr)
- Implemented `ScriptStaticScanner` blocking Java.type, Packages, Polyglot.import, load(, FQCN host refs
- Unit tests prove host class lookup blocked and all mandatory forbidden patterns caught

## Task Commits

Each task was committed atomically:

1. **Task 1: GraalJS Maven deps + ScriptHostAccess** - `b5d0aa0` (feat)
2. **Task 2: GraalJsContextFactory sandbox** - `4ce31e7` (feat)
3. **Task 3: ScriptStaticScanner + ScriptCompileException** - `7b3693c` (feat)

## Files Created/Modified
- `pom.xml` - GraalJS polyglot + js 25.0.2 dependencies
- `src/main/java/com/mockboard/engine/script/ScriptHostAccess.java` - @Export-only HostAccess policy
- `src/main/java/com/mockboard/engine/script/GraalJsContextFactory.java` - per-request sandbox Context factory
- `src/main/java/com/mockboard/engine/script/ScriptStaticScanner.java` - save-time forbidden-pattern scan
- `src/main/java/com/mockboard/engine/script/ScriptCompileException.java` - compile/scan failure exception
- `src/test/java/com/mockboard/engine/script/GraalJsContextFactoryTest.java` - sandbox boundary unit tests
- `src/test/java/com/mockboard/engine/script/ScriptStaticScannerTest.java` - forbidden pattern coverage

## Decisions Made
- Used `org.graalvm.polyglot.io.IOAccess` import (package moved in GraalVM 25.x from `org.graalvm.polyglot.IOAccess`)
- Omitted optional `eval(` pattern from scanner to reduce false positives on benign scripts
- Shared `Engine` singleton for Truffle init amortization; each request still gets fresh `Context` (D-36)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - API change] IOAccess package import**
- **Found during:** Task 2 (GraalJsContextFactory compile)
- **Issue:** `org.graalvm.polyglot.IOAccess` not found in GraalVM 25.0.2
- **Fix:** Changed import to `org.graalvm.polyglot.io.IOAccess`
- **Files modified:** `GraalJsContextFactory.java`
- **Verification:** `GraalJsContextFactoryTest` green
- **Committed in:** `4ce31e7` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (API package move)
**Impact on plan:** Required for compilation on GraalVM 25.x; no scope change.

## Issues Encountered
None beyond GraalVM 25.x IOAccess package relocation (fixed inline).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Ready for 09-02: `ScriptRenderService`, faker/uuid/now `@Export` bridges, compile cache, timeout execution
- `ScriptStaticScanner` ready for `BranchConfigValidator` wiring in 09-04
- Sandbox IT gate (09-03) can build on `GraalJsContextFactory` primitives

---
*Phase: 09-graaljs*
*Completed: 2026-07-08*
