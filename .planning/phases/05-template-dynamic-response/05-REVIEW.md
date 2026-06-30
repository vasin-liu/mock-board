---
phase: 05-template-dynamic-response
reviewed: 2026-06-30T00:00:00Z
depth: standard
files_reviewed: 18
files_reviewed_list:
  - mock-board-ui/e2e/helpers/endpoint.ts
  - mock-board-ui/e2e/templates.spec.ts
  - mock-board-ui/src/api/endpoints.ts
  - mock-board-ui/src/components/EndpointDrawer.tsx
  - mock-board-ui/src/components/TemplateBodyEditor.tsx
  - mock-board-ui/src/components/TemplateHelperCheatSheet.tsx
  - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
  - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
  - src/main/java/com/mockboard/domain/MockConfig.java
  - src/main/java/com/mockboard/engine/matching/MatchResult.java
  - src/main/java/com/mockboard/engine/matching/PathMatcher.java
  - src/main/java/com/mockboard/engine/routing/RoutingTable.java
  - src/main/java/com/mockboard/engine/template/MockboardHandlebars.java
  - src/main/java/com/mockboard/engine/template/TemplateRenderService.java
  - src/main/java/com/mockboard/engine/template/helper/FakerHelper.java
  - src/main/java/com/mockboard/engine/template/helper/RequestHelpers.java
  - src/main/java/com/mockboard/engine/template/helper/TimeHelpers.java
findings:
  critical: 0
  warning: 3
  info: 2
  total: 5
status: issues
---

# Phase 5: Code Review Report

**Reviewed:** 2026-06-30
**Depth:** standard
**Files Reviewed:** 18
**Status:** issues

## Summary

Phase 5 delivers a coherent template pipeline: Handlebars helpers with ThreadLocal request context, save-time compile validation, runtime timeout, faker whitelist, PARAM path capture for `urlParam`, and admin UI with lazy Monaco. Focused unit tests (`TemplateRenderServiceTest`, `FakerHelperTest`, `RequestHelpersTest`, `PathMatcherTest`) pass.

No critical security or correctness defects were found in the happy path. Five lower-severity gaps remain: save-time faker validation can be bypassed via triple-stash syntax, path-param URL decoding can throw on edge-case segments, render timeouts may not reclaim worker threads promptly, and two minor maintainability nits.

## Critical Issues

_None._

## Warnings

### WR-01: Save-time faker whitelist misses triple-stash invocations

**File:** `src/main/java/com/mockboard/engine/template/TemplateRenderService.java:35-36,149-161`
**Issue:** `FAKER_INVOCATION` only matches `{{faker '...'}}` / `{{faker "..."}}`. Templates using triple-stash `{{{faker 'provider.method'}}}` (documented in `TemplateHelperCheatSheet.tsx` for raw JSON) skip `validateFakerPaths` on admin save. Disallowed providers are still blocked at render time, but invalid configs can be saved and only fail on mock-plane calls (500), undermining the “block on save” contract (D-35).
**Fix:** Extend validation to also scan `{{{faker ...}}}` (and optionally unquoted forms), or run a shared `FakerHelper.resolve(path)` dry-run during `validateCompile`:

```java
private static final Pattern FAKER_INVOCATION =
    Pattern.compile("\\{\\{\\{?\\s*faker\\s+(?:'([^']+)'|\"([^\"]+)\")");
```

### WR-02: `urlParam` extraction can throw on malformed percent sequences

**File:** `src/main/java/com/mockboard/engine/matching/PathMatcher.java:59`
**Issue:** `URLDecoder.decode(value, StandardCharsets.UTF_8)` is uncaught. `PathNormalizer.normalizeDecode` already decodes the request path and swallows `IllegalArgumentException`, but a capture like `100%` (from `/users/100%25`) can still make the second decode throw. That propagates through `RoutingTable.match` and yields an unhandled 500 instead of an empty capture or passthrough.
**Fix:** Mirror `PathNormalizer` fail-safe behavior:

```java
try {
    decoded.put(entry.getKey(), URLDecoder.decode(value, StandardCharsets.UTF_8));
} catch (IllegalArgumentException ex) {
    decoded.put(entry.getKey(), value);
}
```

Add a regression test in `PathMatcherTest` for a `%`-trailing segment.

### WR-03: Render timeout may not stop in-flight template work

**File:** `src/main/java/com/mockboard/engine/template/TemplateRenderService.java:96-99`
**Issue:** On `TimeoutException`, `future.cancel(true)` interrupts the worker thread, but Handlebars helper execution (or a stuck native call) may continue until completion. Under sustained abusive templates, daemon worker threads can accumulate work and degrade the shared mock server despite the 1s client-facing timeout (D-39).
**Fix:** Consider tracking timed-out futures and shrinking pool usage, documenting the limitation, or using an isolate-per-render executor with hard abandonment. At minimum, log timed-out `branchId`/`endpointId` at WARN with a metric hook for ops visibility.

## Info

### IN-01: Duplicate template render error logging

**File:** `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java:135-137,94-99`
**Issue:** `resolveResponseBody` logs and rethrows `TemplateRenderException`; `doFilterInternal` logs the same failure again. Doubles log volume on every render error.
**Fix:** Remove the catch/rethrow+log in `resolveResponseBody` and let the outer handler log once, or log only at the outer boundary.

### IN-02: Deprecated `Locale` constructor in FakerHelper

**File:** `src/main/java/com/mockboard/engine/template/helper/FakerHelper.java:16`
**Issue:** `new Locale("zh", "CN")` is deprecated since Java 19. JDK 21 project should use `Locale.of("zh", "CN")`.
**Fix:** One-line replacement; no behavior change.

---

_Reviewed: 2026-06-30_
_Reviewer: Claude (gsd-code-reviewer)_
_Depth: standard_
