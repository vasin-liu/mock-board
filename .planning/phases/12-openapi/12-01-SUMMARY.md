---
phase: 12-openapi
plan: 01
subsystem: testing
tags: [openapi, swagger-parser, nyquist, fixtures, vitest, playwright]

requires:
  - phase: 11-config-import-export
    provides: ImportExportApiTest RANDOM_PORT + RestClient patterns; ImexProperties.maxBytes; ClassPathResource fixtures
provides:
  - OAS 3.0 petstore-mini JSON/YAML + Swagger2 reject + callbacks/webhooks fixtures
  - swagger-parser 2.1.45 Maven pin with dependency:tree green vs springdoc
  - Nyquist RED/skip shells for API, LiveIT, unit gates, Vitest, Playwright
affects: [12-02, 12-03, 12-04, 12-05, 12-07, 12-08]

tech-stack:
  added: [io.swagger.parser.v3:swagger-parser:2.1.45]
  patterns: [Wave 0 Nyquist stubs assert 404 / @Disabled / describe.skip until later waves]

key-files:
  created:
    - src/test/resources/openapi/petstore-mini.json
    - src/test/resources/openapi/petstore-mini.yaml
    - src/test/resources/openapi/swagger2-petstore.json
    - src/test/resources/openapi/with-callbacks-webhooks.yaml
    - src/test/java/com/mockboard/admin/OpenApiImportApiTest.java
    - src/test/java/com/mockboard/admin/OpenApiImportLiveIT.java
    - src/test/java/com/mockboard/admin/openapi/SchemaExampleGeneratorTest.java
    - src/test/java/com/mockboard/admin/openapi/OpenApiDocumentGateTest.java
    - src/test/java/com/mockboard/admin/openapi/OpenApiOperationMapperTest.java
    - mock-board-ui/src/components/OpenApiImportPage.test.tsx
    - mock-board-ui/e2e/openapi-import.spec.ts
  modified:
    - pom.xml

key-decisions:
  - "ApiTest stubs assert HTTP 404 until 12-04/12-05 (keeps surefire green while naming Nyquist targets)"
  - "swagger-parser 2.1.45 coexists with springdoc jakarta swagger-core 2.2.47 — no dependencyManagement alignment needed"

patterns-established:
  - "OpenAPI fixtures under src/test/resources/openapi/ via ClassPathResource"
  - "UI Wave 0 uses describe.skip / test.skip; backend unit uses @Disabled; LiveIT Assumptions.abort"

requirements-completed: [OAS-01, OAS-02, OAS-03, OAS-04, OAS-05]

coverage:
  - id: D1
    description: Classpath OpenAPI 3.0 JSON+YAML mini fixtures and Swagger 2 / callbacks fixtures for D-18/D-19/OAS-05
    requirement: OAS-01
    verification:
      - kind: other
        ref: "Test-Path src/test/resources/openapi/{petstore-mini.json,petstore-mini.yaml,swagger2-petstore.json,with-callbacks-webhooks.yaml}"
        status: pass
    human_judgment: false
  - id: D2
    description: swagger-parser 2.1.45 on Maven classpath with io.swagger* dependency:tree green
    requirement: OAS-01
    verification:
      - kind: other
        ref: "mvn dependency:tree -Dincludes=io.swagger* (BUILD SUCCESS, swagger-parser:2.1.45)"
        status: pass
    human_judgment: false
  - id: D3
    description: Nyquist RED/stub test files for API, LiveIT, unit gates, Vitest, Playwright
    requirement: OAS-01
    verification:
      - kind: unit
        ref: "mvn -Dtest=SchemaExampleGeneratorTest,OpenApiDocumentGateTest,OpenApiOperationMapperTest test"
        status: pass
      - kind: integration
        ref: "mvn -Dtest=OpenApiImportApiTest#previewPetstoreJson test"
        status: pass
      - kind: other
        ref: "paths exist: OpenApiImportLiveIT, OpenApiImportPage.test.tsx, e2e/openapi-import.spec.ts"
        status: pass
    human_judgment: false

duration: 14min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 01: Wave 0 Nyquist stubs + OAS fixtures + swagger-parser Summary

**Pinned swagger-parser 2.1.45 and shipped petstore/Swagger2/callbacks fixtures plus seven Nyquist stub suites for Phase 12 GREEN waves**

## Performance

- **Duration:** 14 min
- **Started:** 2026-07-24T12:05:11Z
- **Completed:** 2026-07-24T12:18:56Z
- **Tasks:** 2
- **Files modified:** 12

## Accomplishments

- Four classpath fixtures under `src/test/resources/openapi/` covering OAS 3.0 JSON/YAML, Swagger 2 reject, and callbacks/webhooks warnings
- Maven pin `io.swagger.parser.v3:swagger-parser:2.1.45` with dependency:tree green alongside springdoc jakarta swagger-core
- Nyquist shells: `OpenApiImportApiTest` (404 stubs), `OpenApiImportLiveIT` (abort), three `@Disabled` unit gates, Vitest `describe.skip`, Playwright `test.skip` + SSRF A1 spike named

## Task Commits

Each task was committed atomically:

1. **Task 1: Golden OpenAPI fixtures + swagger-parser Maven pin** - `53fa791` (chore)
2. **Task 2: RED/stub API, IT, unit, Vitest, Playwright Nyquist files** - `29247c9` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `pom.xml` - swagger-parser 2.1.45 explicit non-BOM dependency
- `src/test/resources/openapi/petstore-mini.json` - OAS 3.0.3 golden (≥2 ops, example + schema-only, `{id}`, tagged + untagged)
- `src/test/resources/openapi/petstore-mini.yaml` - same document as YAML
- `src/test/resources/openapi/swagger2-petstore.json` - D-19 reject fixture
- `src/test/resources/openapi/with-callbacks-webhooks.yaml` - OAS-05 warning fixture + normal HTTP path
- `src/test/java/com/mockboard/admin/OpenApiImportApiTest.java` - RANDOM_PORT RestClient `/api/openapi` stubs
- `src/test/java/com/mockboard/admin/OpenApiImportLiveIT.java` - failsafe LiveIT abort until 12-08
- `src/test/java/com/mockboard/admin/openapi/SchemaExampleGeneratorTest.java` - @Disabled OAS-02 rule stubs
- `src/test/java/com/mockboard/admin/openapi/OpenApiDocumentGateTest.java` - @Disabled gate + SSRF A1 spike
- `src/test/java/com/mockboard/admin/openapi/OpenApiOperationMapperTest.java` - @Disabled mapper stubs
- `mock-board-ui/src/components/OpenApiImportPage.test.tsx` - describe.skip UI contract todos
- `mock-board-ui/e2e/openapi-import.spec.ts` - test.skip paste→import→mock-plane journey

## Decisions Made

- ApiTest methods assert `404 NOT_FOUND` (not failing asserts) so surefire stays green while Nyquist method names exist for 12-04/12-05
- No `dependencyManagement` alignment: parser brings non-jakarta swagger-core 2.2.52; springdoc keeps jakarta 2.2.47 — coexistence OK

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Wave 0 gaps from `12-VALIDATION.md` closed on disk
- Ready for `12-02` (document gate / DTOs / max-bytes) using fixtures + named stubs

## Self-Check: PASSED

- All 11 artifact paths exist (`[ -f ]` equivalent)
- `git log --grep=12-01` returns ≥2 task commits (`53fa791`, `29247c9`)
- Task acceptance criteria verified (pom pin, fixtures, stub markers, `/api/openapi` path)
- Plan verification: four fixtures + swagger-parser + seven stubs present; full ApiTest GREEN not required this wave

---
*Phase: 12-openapi*
*Completed: 2026-07-24*
