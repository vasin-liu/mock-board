---
phase: 12-openapi
reviewed: 2026-07-25T00:14:00Z
depth: quick
files_reviewed: 18
files_reviewed_list:
  - src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java
  - src/main/java/com/mockboard/admin/openapi/OpenApiOperationMapper.java
  - src/main/java/com/mockboard/admin/openapi/OpenApiUnsupportedScanner.java
  - src/main/java/com/mockboard/admin/openapi/SchemaExampleGenerator.java
  - src/main/java/com/mockboard/admin/OpenApiImportController.java
  - src/main/java/com/mockboard/admin/OpenApiImportService.java
  - src/main/java/com/mockboard/admin/OpenApiImportTransactionApplier.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiConflictAction.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiImportRequest.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiImportResult.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiOperationPreview.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiPreviewRequest.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiPreviewResponse.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiSelection.java
  - src/main/java/com/mockboard/admin/dto/openapi/OpenApiWarningItem.java
  - src/main/java/com/mockboard/config/SpaFallbackConfig.java
  - mock-board-ui/src/api/openapi.ts
  - mock-board-ui/src/components/OpenApiImportPage.tsx
findings:
  critical: 0
  warning: 3
  info: 3
  total: 6
status: issues
---

# Phase 12: Code Review Report

**Reviewed:** 2026-07-25
**Depth:** quick
**Files Reviewed:** 18
**Status:** issues

## Summary

OpenAPI import is structured soundly for the advisory focus areas: `OpenAPIParser.readContents` only (no `readLocation`), empty `remoteRefAllowList` + `setSafelyResolveURL(true)`, UTF-8 `maxBytes` gate (shared `ImexProperties`, default 10 MiB), validate-all-then-write in a dedicated `@Transactional` applier, and `RouteRegistry.rebuild()` outside the TX (D-21). Schema example walk caps `$ref` depth at 8 with cycle detection; mapped bodies stay `BodyMode.STATIC` (no GraalJS on import). SPA fallback registers `/openapi`.

No critical SSRF/credential issues found at quick depth. Three warnings remain around overwrite semantics for duplicate method+path rows, misleading UI copy after post-commit rebuild failure, and payload size enforcement only after full request deserialization.

## Critical Issues

_None._

## Warnings

### WR-01: OVERWRITE updates only the first duplicate method+path row

**File:** `src/main/java/com/mockboard/admin/OpenApiImportTransactionApplier.java:79-84`
**Issue:** When `findAllByMethodAndPath` returns multiple endpoints (allowed by V2 multi-rule / migration history), OVERWRITE mutates `existing.getFirst()` only. Sibling rows keep old config/priority and still participate in LIVE matching after rebuild — silent partial overwrite.
**Fix:** Reject import when `existing.size() > 1` with a clear ProblemDetail, or OVERWRITE/merge all siblings (or delete extras) under an explicit product rule.

### WR-02: UI claims DB unchanged on any import failure, including post-commit rebuild errors

**File:** `mock-board-ui/src/components/OpenApiImportPage.tsx:248-258`
**Also:** `src/main/java/com/mockboard/admin/OpenApiImportService.java:87-90`
**Issue:** `importOpenApi` commits via the applier, then calls `routeRegistry.rebuild()`. If rebuild (or a 5xx after commit) fails, the UI sets `导入失败，数据库未更改` — but the transaction already committed. Users may re-import and double-create or assume a clean rollback.
**Fix:** Split copy: validation/`!result.ok` with known rollback codes → keep “未更改”; network/5xx after a successful apply → “数据可能已写入，请刷新列表确认路由是否生效”. Optionally catch rebuild failures server-side and return 200 with a warning flag after successful persist.

### WR-03: `maxBytes` runs after full JSON body deserialization

**File:** `src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java:56-66`
**Issue:** Same class of DoS gap as Phase 11 IMEX: Spring/Jackson materializes `OpenApiPreviewRequest`/`OpenApiImportRequest.content` before the gate’s UTF-8 length check. A client can force large heap use up to container/Tomcat limits regardless of `ImexProperties.maxBytes`.
**Fix:** Enforce an early servlet/filter or Spring `max-http-post-size` / multipart-equivalent bound aligned with `mockboard.imex.max-bytes`, or reject oversized `Content-Length` before controller entry.

## Info

### IN-01: YAML version sniff uses unrestricted `new Yaml().load`

**File:** `src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java:111`
**Note:** Prefer an explicit `SafeConstructor` / `LoaderOptions` (code-point / nesting limits) even if the dependency defaults to safe tags — documents intent and resists YAML alias bombs within the 10 MiB ceiling.

### IN-02: Empty selected set is a successful no-op

**File:** `src/main/java/com/mockboard/admin/OpenApiImportTransactionApplier.java:62-96`
**Note:** API accepts `selections` with zero `selected: true` and returns `0/0/0` then rebuilds. UI guards `selectedCount >= 1`; consider a server-side `selections must not be empty` for defense in depth.

### IN-03: External `$ref` rejection is message-heuristic

**File:** `src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java:186-208`
**Note:** `hasUnresolvedExternalRef` matches parser message substrings. Real SSRF control is empty allowlist + `safelyResolveURL` + `readContents`. Keep the heuristic as defense-in-depth; do not rely on it alone if parser messaging changes.

## Review Summary

| Severity | Count | Status |
|----------|-------|--------|
| CRITICAL | 0     | pass   |
| Warning  | 3     | warn   |
| Info     | 3     | note   |

**Verdict:** WARNING — advisory only; no blockers. Prefer fixing WR-01/WR-02 before treating OpenAPI overwrite + failure UX as production-hardened.
