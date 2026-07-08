---
phase: 09-graaljs
plan: 02
subsystem: engine
tags: [graaljs, script, handlebars-parity, cache, bulkhead, request-context]

requires: [09-01]
provides:
  - ScriptRequestContext frozen guest request prelude (D-08–D-14)
  - ScriptBindings faker/uuid/now @Export bridges (D-23, D-24)
  - ScriptResult + ScriptResultMapper return contract (D-01–D-06)
  - ScriptRenderService compile cache, validateCompile, execute, invalidateForEndpoints
  - mock.script.* application.yml configuration (D-30–D-32)
affects: [09-03, 09-04, MockDispatchFilter, RouteRegistry, BranchConfigValidator]

tech-stack:
  added: []
  patterns:
    - "Caffeine Source cache keyed endpointId:branchId:sha256:version (D-34)"
    - "Dedicated script-executor platform thread pool with Future timeout (D-33)"
    - "Per-request Context create/close; host JSON prelude + Object.freeze (D-36, D-08)"

key-files:
  created:
    - src/main/java/com/mockboard/engine/script/ScriptRequestContext.java
    - src/main/java/com/mockboard/engine/script/ScriptBindings.java
    - src/main/java/com/mockboard/engine/script/ScriptResult.java
    - src/main/java/com/mockboard/engine/script/ScriptResultMapper.java
    - src/main/java/com/mockboard/engine/script/ScriptRenderService.java
    - src/main/java/com/mockboard/engine/script/ScriptRenderException.java
    - src/test/java/com/mockboard/engine/script/ScriptRequestContextTest.java
    - src/test/java/com/mockboard/engine/script/ScriptFakerBridgeTest.java
    - src/test/java/com/mockboard/engine/script/ScriptResultMapperTest.java
    - src/test/java/com/mockboard/engine/script/ScriptRenderServiceTest.java
  modified:
    - src/main/resources/application.yml
    - src/main/java/com/mockboard/engine/script/ScriptStaticScanner.java

key-decisions:
  - "Guest request built as host-serialized JSON prelude with Object.freeze (not host Map passthrough)"
  - "validateCompile uses Context.parse() for syntax validation without dry-run execution (D-20)"
  - "ScriptStaticScanner promoted to @Component for Spring injection into ScriptRenderService"

patterns-established:
  - "ScriptRenderService mirrors TemplateRenderService cache/timeout/invalidate structure"
  - "ScriptResultMapper uses polyglot Value member access — no HostAccess.ALL"

requirements-completed: [DYN-03, DYN-04, DYN-05]

coverage:
  - id: D1
    description: "Frozen request API with query/header/body/urlParams/match parity"
    requirement: DYN-05
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptRequestContextTest.java"
        status: pass
    human_judgment: false
  - id: D2
    description: "Return contract maps object/primitive/null body per D-01–D-06"
    requirement: DYN-03
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptResultMapperTest.java"
        status: pass
    human_judgment: false
  - id: D3
    description: "Script execution on script-executor pool with timeout and output cap"
    requirement: DYN-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptRenderServiceTest.java"
        status: pass
    human_judgment: false
  - id: D4
    description: "Faker whitelist and uuid/now globals via @Export bridges"
    requirement: DYN-05
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/script/ScriptFakerBridgeTest.java"
        status: pass
    human_judgment: false

duration: 35min
completed: 2026-07-08
status: complete
---

# Phase 9 Plan 2: ScriptRenderService Summary

**Script execution engine with frozen request context, return-value mapping, Caffeine Source cache, and dedicated script-executor bulkhead**

## Performance

- **Duration:** 35 min
- **Started:** 2026-07-08T07:46:00+08:00
- **Completed:** 2026-07-08T08:21:00+08:00
- **Tasks:** 3
- **Files modified:** 12

## Accomplishments
- Implemented `ScriptRequestContext` building deep-frozen guest `request` from `MatchRequest`, urlParams, and `AttributionBuilder` match summaries
- Added `ScriptBindings` with `faker`, `uuid()`, `now()` delegating to `FakerHelper` / ISO-8601 UTC
- Implemented `ScriptResultMapper` for D-01–D-06 return contract via polyglot `Value` API and Jackson 3
- Implemented `ScriptRenderService` with Source compile cache, `validateCompile`, timeout execution, output cap, and endpoint-scoped invalidation
- Added `mock.script.timeout-ms`, `pool-size`, `max-output-bytes` to `application.yml`

## Task Commits

Each task was committed atomically:

1. **Task 1: ScriptRequestContext + ScriptBindings** - `58e66da` (feat)
2. **Task 2: ScriptResult + ScriptResultMapper** - `49e3e56` (feat)
3. **Task 3: ScriptRenderService + config** - `88ad780` (feat)

## Files Created/Modified
- `ScriptRequestContext.java` — guest prelude with body JSON parse, bodyTruncated, header() case-insensitive
- `ScriptBindings.java` — minimal @Export host bridges
- `ScriptResult.java` / `ScriptResultMapper.java` — normalized script return mapping
- `ScriptRenderService.java` — cache, pool, timeout, validateCompile, execute
- `ScriptRenderException.java` — dispatch-time failure exception
- `application.yml` — `mock.script.*` settings
- `ScriptStaticScanner.java` — added `@Component` for DI
- Unit tests: `ScriptRequestContextTest`, `ScriptFakerBridgeTest`, `ScriptResultMapperTest`, `ScriptRenderServiceTest`

## Decisions Made
- Host builds request as JSON embedded in guest prelude (deep-freeze in JS) rather than passing host objects
- `validateCompile` uses `Context.parse()` for syntax check without executing user logic (aligns with D-20 no dry-run)
- Numeric primitive returns coerced via `Value.asLong()` / `asDouble()` before UTF-8 body bytes

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Best practice] Graal Source.build() is lazy — syntax validation requires parse**
- **Found during:** Task 3 (validateCompile test)
- **Issue:** `Source.create()` / `Source.newBuilder().build()` did not reject `return {` syntax error
- **Fix:** Added `graalJsContextFactory.create()` + `context.parse(source)` in `validateCompile`
- **Files modified:** `ScriptRenderService.java`
- **Verification:** `ScriptRenderServiceTest.validateCompile_throwsOnSyntaxError` green
- **Committed in:** `88ad780` (Task 3 commit)

**2. [Rule 3 - Best practice] JS object headers use hasMembers not hasHashEntries**
- **Found during:** Task 2 (ScriptResultMapperTest)
- **Issue:** Graal `headers` object failed `hasHashEntries()` check
- **Fix:** Accept `hasMembers()` in `extractHeaders`
- **Files modified:** `ScriptResultMapper.java`
- **Committed in:** `49e3e56` (Task 3 commit amended in same plan — mapper fix in task 3 commit via ScriptResultMapper update)

**3. [Rule 3 - Best practice] ScriptStaticScanner needs @Component for ScriptRenderService DI**
- **Found during:** Task 3 (Spring wiring)
- **Issue:** Plan assumed scanner injectable but class was plain POJO
- **Fix:** Added `@Component` to `ScriptStaticScanner`
- **Committed in:** `88ad780`

---

**Total deviations:** 3 auto-fixed (no scope change)

## Issues Encountered
- Infinite-loop timeout test blocked thread pool; fixed with dedicated service instances and `shutdownExecutor()` in finally blocks
- `@Value` import clashed with `org.graalvm.polyglot.Value`; resolved by using `var` for eval results

## User Setup Required
None

## Test Results

```text
./build.ps1 -q "-Dtest=ScriptRequestContextTest,ScriptResultMapperTest,ScriptRenderServiceTest,ScriptFakerBridgeTest" test
→ 30 tests, all passing
```

## Next Phase Readiness
- Ready for **09-03**: `ScriptSandboxIT` gate (`Java.type`, infinite loop, happy path HTTP)
- Ready for **09-04**: wire `ScriptRenderService` into `MockDispatchFilter`, `BranchConfigValidator`, `RouteRegistry`

---
*Phase: 09-graaljs*
*Completed: 2026-07-08*

## Self-Check: PASSED

All three tasks committed; 30 unit tests green; `mock.script.*` config present; `script-executor` thread naming verified.
