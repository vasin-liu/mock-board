# Stack Research

**Domain:** mock-board v2.4 — Multipart field matching + call-log near-miss
**Researched:** 2026-08-08
**Confidence:** HIGH

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| JDK 21 + Spring Boot 4.1 | (locked) | Runtime | No stack change; extend existing MVC + dual-port app |
| Servlet `Part` / multipart support | Jakarta EE 11 (Boot 4) | Parse `multipart/form-data` on mock + try-match paths | Standard; avoids new MIME libraries; Spring can enable multipart on mock servlet |
| Existing `BodyMatcher` / `BodyMatchType` | first-party | New match type(s) for form fields | Same diagnose + BranchSelector seams as JSON_ASSERT |
| Existing `NearMissDiagnostics` | first-party | Rank near-misses for log detail | Already panel-only; F08-LOG reuses, never feeds BranchSelector |
| React 19 + Ant Design 6 | (locked) | Studio field UI + CallLogs near-miss section | Extract/share `NearMissSection` from TryMatchPanel |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| *(none new)* | — | — | Prefer zero Maven/npm additions |
| Apache Commons FileUpload / mime4j | — | Raw multipart parse | **Only if** servlet `getParts()` conflicts with bounded raw-byte reader or try-match pasted bodies; otherwise skip |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| JUnit + MockMvc / RestClient ITs | Multipart match + soft-miss + size caps | MultipartEntityBuilder / MockMultipartFile style fixtures |
| Vitest + RTL | Matching Studio multipart rows + CallLogs near-miss | Reuse NearMissSection tests from TryMatchPanel |
| Playwright | Optional journey: configure multipart → call → log near-miss | If UI journey is in scope for phase |

## Installation

```bash
# No new dependencies expected for v2.4 baseline.
# If servlet multipart is insufficient for try-match paste reconstruction:
# evaluate Apache Commons FileUpload / mime4j only after a phase research spike.
```

## Alternatives Considered

| Category | Recommended | Alternative | Why Not |
|----------|-------------|-------------|---------|
| Multipart parse | Servlet `Part` API | WireMock embedding / mime4j first | Embedding out of scope; mime4j only if Parts path blocked |
| Field match model | New `BodyMatchType` + field rules on `BodyRule` (or sibling) | Reuse CONTAINS on raw multipart text | Brittle (boundaries); WireMock proves part-name matching is table stakes |
| Log near-miss | Recompute from snapshot via admin evaluate/diagnose | Persist nearMiss JSON on `request_log` | v2.3 explicitly deferred persistence; avoids schema + stale ranking |
| UI near-miss | Extract shared `NearMissSection` | Duplicate list markup in CallLogsPage | Drift risk vs “isomorphic with panel” goal |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| New ranking / distance libraries | NearMissDiagnostics already ships K-cap ranking | Existing diagnostics |
| Browser direct multipart to mock for Studio config | Dual-port + CORS complexity | Admin evaluate + optional live send (already shipped) |
| Always parsing unbounded file bytes into memory for match | Shared-server DoS | Cap part count/size; match filename/presence/text fields first |
| Embedding WireMock multipartPatterns wholesale | Constrains data model / IMEX | Narrow field-name match surface for v2.4 |

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|---------|
| Spring Boot 4.1 multipart | Tomcat 11 / Servlet 6.1 | Enable multipart on **mock** plane carefully; admin already may have defaults |
| Existing Flyway schemaVersion 1 IMEX | Additive BodyMatchType | Unknown types must fail-loud (COMPAT-01 pattern) |
| Request snapshot (~64 KiB truncate) | Multipart bodies | Snapshot may omit/truncate parts — log near-miss honesty Alerts required |

## Sources

- Codebase: `RequestBodyReader` currently returns `null` for `multipart/*` (hard gate for F04)
- Codebase: `NearMissDiagnostics` + `TryMatchPanel.NearMissSection` (F08-LOG reuse target)
- WireMock docs: `withMultipartRequestBody` / part name + body matchers (table-stakes reference)
- PROJECT.md v2.4 scope: multipart field-name only; no text/XML raw; no NEAR-F01
