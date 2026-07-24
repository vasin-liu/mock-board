---
phase: 12-openapi
plan: 02
subsystem: api
tags: [openapi, document-gate, dto, swagger-parser, imex-properties, validation]

requires:
  - phase: 12-openapi
    provides: swagger-parser 2.1.45 pin; petstore/Swagger2 fixtures; OpenApiDocumentGateTest Nyquist stub
provides:
  - OpenAPI preview/import DTO contracts under dto/openapi (pass-through content)
  - CODE_OAS_VALIDATION on ImportValidationException
  - OpenApiDocumentGate enforcing D-18/D-19/D-20 + SSRF-safe readContents
affects: [12-03, 12-04, 12-05]

tech-stack:
  added: []
  patterns:
    - "Sniff swagger/openapi top-level keys before OpenAPIParser.readContents"
    - "Reuse ImexProperties.maxBytes for raw OAS UTF-8 length (D-20)"
    - "OpenApiConflictAction SKIP|OVERWRITE only; missing conflict action defaults SKIP"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiPreviewRequest.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiPreviewResponse.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiOperationPreview.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiWarningItem.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiImportRequest.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiSelection.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiImportResult.java
    - src/main/java/com/mockboard/admin/dto/openapi/OpenApiConflictAction.java
    - src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java
  modified:
    - src/main/java/com/mockboard/admin/ImportValidationException.java
    - src/test/java/com/mockboard/admin/openapi/OpenApiDocumentGateTest.java

key-decisions:
  - "Sniff with tools.jackson (JSON) + SnakeYAML (YAML); keep swagger Jackson 2 inside parser only"
  - "ParseOptions safelyResolveURL=true + empty allowList; hard-fail unresolved external $ref messages"

patterns-established:
  - "DocumentGate.parse(content) is the single entry before mappers — maxBytes → sniff → readContents"
  - "Selection key javadoc: METHOD + space + normalizedPath on OpenApiOperationPreview / OpenApiSelection"

requirements-completed: [OAS-01, OAS-05]

coverage:
  - id: D1
    description: OpenAPI preview/import DTO records + CODE_OAS_VALIDATION for pass-through API shape
    requirement: OAS-01
    verification:
      - kind: other
        ref: "Test-Path dto/openapi/{OpenApiPreviewRequest,OpenApiImportRequest,OpenApiConflictAction,OpenApiImportResult}.java + Select-String OAS_VALIDATION"
        status: pass
    human_judgment: false
  - id: D2
    description: OpenApiDocumentGate rejects Swagger2/non-3.x/malformed/oversized and accepts OAS 3.0/3.1
    requirement: OAS-01
    verification:
      - kind: unit
        ref: "OpenApiDocumentGateTest#rejectSwagger2|rejectPayloadTooLarge|acceptOas30Json|acceptOas31Json"
        status: pass
    human_judgment: false
  - id: D3
    description: External $ref fails closed without network/WireMock (SSRF A1)
    requirement: OAS-01
    verification:
      - kind: unit
        ref: "OpenApiDocumentGateTest#readContentsMustNotNetworkOnExternalRef"
        status: pass
    human_judgment: false
  - id: D4
    description: Warning DTO shape ready for OAS-05 unsupported-feature Alert (kind/location/message)
    requirement: OAS-05
    verification:
      - kind: other
        ref: "OpenApiWarningItem.java record components kind, location, message"
        status: pass
    human_judgment: false

duration: 18min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 02: OpenAPI DTOs + DocumentGate Summary

**Pass-through OpenAPI DTO contracts plus OpenApiDocumentGate that rejects Swagger 2 / non-3.x / oversized docs and hard-fails external `$ref` before draft mapping**

## Performance

- **Duration:** 18 min
- **Started:** 2026-07-24T12:24:16Z
- **Completed:** 2026-07-24T12:43:00Z
- **Tasks:** 2
- **Files modified:** 11

## Accomplishments

- Locked `dto/openapi/*` Jakarta records for preview/import pass-through (D-02) with SKIP|OVERWRITE-only conflict enum (D-13/D-14)
- Added `ImportValidationException.CODE_OAS_VALIDATION` for ProblemDetail forwarding
- `OpenApiDocumentGate` enforces UTF-8 maxBytes (D-20), version sniff before parser (D-18/D-19), and SSRF-safe `readContents` with external-ref hard-fail
- Green `OpenApiDocumentGateTest` (9 tests): reject + accept 3.x + payload + external `$ref`

## Task Commits

Each task was committed atomically:

1. **Task 1: OpenAPI preview/import DTO records + OAS_VALIDATION code** - `4e2cf5c` (feat)
2. **Task 2: OpenApiDocumentGate — sniff, parse, max-bytes, SSRF-safe readContents** - `a5700ff` (test RED) → `705fe82` (feat GREEN)

**Plan metadata:** (this commit)

## Files Created/Modified

- `ImportValidationException.java` - `CODE_OAS_VALIDATION`
- `dto/openapi/OpenApiPreviewRequest.java` - `@NotBlank content` + optional filename
- `dto/openapi/OpenApiPreviewResponse.java` - operations + warnings
- `dto/openapi/OpenApiOperationPreview.java` - key/method/path/tags/statusCodes/exists/defaultAction
- `dto/openapi/OpenApiWarningItem.java` - kind/location/message (OAS-05)
- `dto/openapi/OpenApiImportRequest.java` - content + selections
- `dto/openapi/OpenApiSelection.java` - key/selected/action
- `dto/openapi/OpenApiImportResult.java` - created/overwritten/skipped only
- `dto/openapi/OpenApiConflictAction.java` - SKIP, OVERWRITE
- `openapi/OpenApiDocumentGate.java` - maxBytes + sniff + readContents gate
- `openapi/OpenApiDocumentGateTest.java` - enabled Nyquist suite (9 green)

## Decisions Made

- Sniff JSON via Boot `tools.jackson.ObjectMapper` and YAML via SnakeYAML so app code stays off swagger’s Jackson 2 APIs
- `ParseOptions`: resolve/resolveFully on; `safelyResolveURL=true` with empty allow-list; never `legacyYamlDeserialization`; never `readLocation`

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for `12-03` (schema example generator / operation mapper) and later preview service wiring on `OpenApiDocumentGate.parse`
- DTOs ready for `12-04` controller/service wave

## Self-Check: PASSED

- All key artifact paths exist on disk
- `git log --grep=12-02` returns ≥3 commits (`4e2cf5c`, `a5700ff`, `705fe82`)
- Task acceptance criteria verified (OAS_VALIDATION, SKIP|OVERWRITE, ImportResult components, NotBlank content)
- Plan verification: `./build.ps1 "-Dtest=OpenApiDocumentGateTest" test` → Tests run: 9, Failures: 0, BUILD SUCCESS

---
*Phase: 12-openapi*
*Completed: 2026-07-24*
