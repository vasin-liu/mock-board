---
phase: 11-config-import-export
reviewed: 2026-07-24T00:47:00Z
depth: standard
files_reviewed: 38
files_reviewed_list:
  - mock-board-ui/e2e/imex.spec.ts
  - mock-board-ui/src/App.smoke.test.tsx
  - mock-board-ui/src/App.tsx
  - mock-board-ui/src/api/imex.ts
  - mock-board-ui/src/components/ConfigMigrationPage.test.tsx
  - mock-board-ui/src/components/ConfigMigrationPage.tsx
  - src/main/java/com/mockboard/MockBoardApplication.java
  - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
  - src/main/java/com/mockboard/admin/GlobalSettingsService.java
  - src/main/java/com/mockboard/admin/ImexProperties.java
  - src/main/java/com/mockboard/admin/ImportExportController.java
  - src/main/java/com/mockboard/admin/ImportExportService.java
  - src/main/java/com/mockboard/admin/ImportTransactionApplier.java
  - src/main/java/com/mockboard/admin/ImportValidationException.java
  - src/main/java/com/mockboard/admin/dto/imex/ConfigPackageDocument.java
  - src/main/java/com/mockboard/admin/dto/imex/ConflictAction.java
  - src/main/java/com/mockboard/admin/dto/imex/ConflictItem.java
  - src/main/java/com/mockboard/admin/dto/imex/ConflictType.java
  - src/main/java/com/mockboard/admin/dto/imex/ExportRequest.java
  - src/main/java/com/mockboard/admin/dto/imex/ImportRequest.java
  - src/main/java/com/mockboard/admin/dto/imex/ImportResult.java
  - src/main/java/com/mockboard/admin/dto/imex/ImportStrategy.java
  - src/main/java/com/mockboard/admin/dto/imex/PackageEndpoint.java
  - src/main/java/com/mockboard/admin/dto/imex/PackageSettings.java
  - src/main/java/com/mockboard/admin/dto/imex/PreviewRequest.java
  - src/main/java/com/mockboard/admin/dto/imex/PreviewResponse.java
  - src/main/java/com/mockboard/admin/dto/imex/Resolution.java
  - src/main/java/com/mockboard/config/SpaFallbackConfig.java
  - src/main/java/com/mockboard/domain/MockEndpoint.java
  - src/main/resources/application.yml
  - src/test/java/com/mockboard/admin/ImexPropertiesTest.java
  - src/test/java/com/mockboard/admin/ImportExportApiTest.java
  - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
  - src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java
  - src/test/resources/imex/conflict-id.json
  - src/test/resources/imex/conflict-path-method.json
  - src/test/resources/imex/unsupported-schema.json
  - src/test/resources/imex/valid-minimal.json
findings:
  critical: 0
  warning: 3
  info: 3
  total: 6
status: issues
---

# Phase 11: Code Review Report

**Reviewed:** 2026-07-24
**Depth:** standard
**Files Reviewed:** 38
**Status:** issues

## Summary

Phase 11 delivers a coherent IMEX pipeline: versioned package DTOs, preview (ID then method+path), transactional MERGE/REPLACE via a dedicated `ImportTransactionApplier`, post-commit `RouteRegistry.rebuild()`, ProblemDetail validation mapping, and a ConfigMigrationPage with D-09 confirm word + error/success Alerts. ApiTests cover merge actions, REPLACE wipe/logs retention, preserve-ID LIVE round-trip, and schema rejection; UI Vitest/E2E cover confirm word and journey.

No critical data-corruption path found in the happy path (validate-all-then-write, rebuild outside tx, endpoints-only `deleteAllInBatch`). Three warnings remain: Persistable `newForImport` sticky flag can break MERGE of same-method+path packages; max-bytes is enforced only after full JSON parse (DoS gap); REPLACE UI still exposes conflict actions the server ignores.

## Critical Issues

_None._

## Warnings

### WR-01: `newForImport` stays true after persist — MERGE can re-`persist` in-batch

**File:** `src/main/java/com/mockboard/domain/MockEndpoint.java:85-97`
**Also:** `src/main/java/com/mockboard/admin/ImportTransactionApplier.java:109-120,166-171`
**Issue:** `markNewForImport()` is cleared only in `@PostLoad`. After `insertNew` → `save()` (persist), the managed entity keeps `newForImport=true`, so `Persistable.isNew()` remains true. In MERGE, a later package row that conflicts on method+path (or ID) with an endpoint inserted earlier in the **same** transaction takes the OVERWRITE branch and calls `endpointRepository.save(conflictLocal)`. Spring Data sees `isNew()==true` and calls `persist` again on an already-persistent instance → failure and full rollback.

This is reachable for a legitimate export: V2 explicitly allows duplicate method+path (multi-rule endpoints). Exporting those rows and MERGE-importing into an empty (or non-ID-overlapping) target inserts the first, then OVERWRITEs the second against the sticky-new row.

**Fix:** Clear the flag on successful persist, e.g. add `@PostPersist` alongside `@PostLoad`, or clear immediately after `save` in `insertNew`:

```java
@PostPersist
@PostLoad
void clearNewForImport() {
    this.newForImport = false;
}
```

Add a regression ApiTest: seed two GET same-path endpoints → export → wipe/empty → MERGE import package → expect 200 (or at least assert current failure mode is fixed).

### WR-02: Payload size limit applied after full request-body deserialization

**File:** `src/main/java/com/mockboard/admin/ImportExportService.java:161-174`
**Also:** `ImportTransactionApplier.java:207-220`, `application.yml` (`mock.imex.max-bytes`)
**Issue:** `enforceMaxBytes` re-serializes an already-parsed `ConfigPackageDocument`. Tomcat/Spring still accept and materialize the entire JSON graph first. There is no servlet/`server.tomcat` max HTTP body bound for admin JSON. On a shared LAN deployment (project default bind `0.0.0.0`), a large POST to `/preview` or `/import` can exhaust heap before `PAYLOAD_TOO_LARGE` runs. RESEARCH A5/V14 called for a size ceiling specifically against oversized JSON DoS; late enforcement only partially meets that.

**Fix (defense in depth):** Prefer at least one of:
1. Reject early when `Content-Length` exceeds `mock.imex.max-bytes` (filter or `HandlerInterceptor` on `/api/import-export/**`).
2. Configure a container max swallow/post size aligned with `mock.imex.max-bytes`.
3. Keep the serialized-document check as a second line (schema-aware) after parse.

Add an ApiTest that posts a body larger than max-bytes (or a test-profile lower limit) and asserts `400` + `code=PAYLOAD_TOO_LARGE` without relying only on unit mapping tests.

### WR-03: REPLACE preview still shows conflict action Selects that import ignores

**File:** `mock-board-ui/src/components/ConfigMigrationPage.tsx:626-649,323-328`
**Also:** `ImportTransactionApplier.java:145-163` (`applyReplace` never reads `resolutions`)
**Issue:** For `strategy === 'REPLACE'`, the page correctly warns that all local endpoints will be deleted, but if `conflicts.length > 0` it still renders the MERGE conflict table with OVERWRITE/SKIP/CREATE dropdowns. Commit always sends `resolutions`, yet REPLACE apply discards them. Users can believe SKIP/CREATE will preserve or duplicate locals; server always wipes endpoints then inserts the package.

**Fix:** When strategy is REPLACE, omit the action column / conflict table (keep the wipe Alert + local count), or show a read-only “将被删除后重建” list without Selects. Do not send MERGE resolutions on REPLACE.

## Info

### IN-01: No end-to-end ApiTest for `PAYLOAD_TOO_LARGE`

**File:** `src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java` (mapping only); `ImexPropertiesTest.java` (default binding)
**Issue:** Handler mapping and property default are covered; nothing asserts the preview/import service path actually measures size and returns ProblemDetail `PAYLOAD_TOO_LARGE` under a lowered `mock.imex.max-bytes`.
**Fix:** `@TestPropertySource(properties = "mock.imex.max-bytes=512")` + oversized document fixture on `/preview` or `/import`.

### IN-02: Preview vs import endpoint validation asymmetry

**File:** `ImportExportService.java:188-210` vs `ImportTransactionApplier.java:234-257`
**Issue:** Preview `lightValidateEndpoints` skips branch validation when `config`/`responses` is null; import runs `MockConfig.ensureResponses` then validates (synthesizing a default branch). Empty/`null` config packages can therefore behave differently on preview vs direct API import. UI gates commit on successful preview, so impact is mostly API-only clients.
**Fix:** Share one validate helper used by both preview and apply (always `ensureResponses` before `branchConfigValidator`).

### IN-03: Duplicated size/schema helpers; dead MERGE/REPLACE ternary

**File:** `ImportExportService` + `ImportTransactionApplier` (`enforceMaxBytes` / `enforceSchemaVersion` copies); `ConfigMigrationPage.tsx:327`
**Issue:** Size/schema logic is copy-pasted across beans (drift risk). UI `resolutions: strategy === 'MERGE' ? buildResolutions() : buildResolutions()` is a no-op ternary.
**Fix:** Extract shared validators to one component; send `resolutions: strategy === 'MERGE' ? buildResolutions() : []`.

## Focus-area checklist

| Area | Verdict |
|------|---------|
| Transactional MERGE/REPLACE + rollback | Pass — dedicated applier bean; validate-all before writes; REPLACE wipe rolls back on mid-batch validation failure (`replaceRollback`) |
| LIVE rebuild after commit | Pass — `importPackage` rebuilds only after successful `apply` return (tx committed) |
| ID preserve / Persistable / `@PrePersist` | Mostly pass; **WR-01** sticky `newForImport` on in-batch OVERWRITE |
| Preview ID then path+method | Pass — matches D-06; `conflictKey` = local UUID |
| Payload / schemaVersion + ProblemDetail | Schema pass; size **WR-02** (late enforcement) |
| REPLACE Modal + error Alerts | Pass — confirm word「替换」, backup checkbox, error `errors[]` Alert |
| REPLACE wipe safety | UI D-09/D-12 pass; API REPLACE remains intentional (no confirm token); logs retained |

## Review Summary

| Severity | Count | Status |
|----------|-------|--------|
| CRITICAL | 0     | pass   |
| HIGH/Warning | 3  | warn   |
| MEDIUM/Info | 3   | info   |
| LOW      | 0     | note   |

**Verdict:** WARNING — 3 Warning issues should be resolved (or explicitly accepted) before treating Phase 11 as closed.

---

_Reviewed: 2026-07-24_
_Reviewer: Composer (gsd-code-reviewer)_
_Depth: standard_
