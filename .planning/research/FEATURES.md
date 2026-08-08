# Feature Research

**Domain:** mock-board v2.4 — Multipart matching + log near-miss
**Researched:** 2026-08-08
**Confidence:** HIGH

## Feature Landscape

### Table Stakes (Users Expect These)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Multipart field-name match | Upload APIs are common; WireMock/Mockoon expose part matching | MEDIUM | Today body snapshot is `null` for multipart → rules silently soft-miss |
| Text field value ops (equals / contains / present) | Form fields carry tokens, types, user ids | MEDIUM | File binary equality is optional/defer |
| Studio UI for multipart rules | Matching Studio is the config surface | MEDIUM | Align with Query/Header compact rows + Chinese summary |
| Diagnose + try-match for multipart | Panel near-miss already teaches diagnose UX | MEDIUM | Need part-aware BodyMatcher.diagnose |
| Call-log detail near-miss (isomorphic panel) | Users debug misses from logs, not only Studio | LOW–MEDIUM | Reuse NearMissSection + recompute from snapshot |

### Differentiators (Competitive Advantage)

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Field-first, not WireMock-complete | Faster UX for “field X must be present / equal” | LOW | Defer nested part headers / ANY|ALL multipartPatterns |
| Panel ↔ Log identical near-miss copy | One mental model for failed Q/H/B rules | LOW | Extract shared component; same DTO shape |
| Honesty when snapshot incomplete | Truncated/multipart-opaque logs don’t fake certainty | LOW | Alert like Phase 20 seed warnings |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Binary file content equality | “Match uploaded PDF bytes” | Memory/DoS; unstable fixtures | Match part **name** + optional filename / size class |
| Persist near-miss on every request_log | Instant expand | Schema bloat; ranking drift; hot-path cost | Recompute on detail expand from snapshot |
| Always-on near-miss in mock 404 JSON | Client-visible debug | Leaks config; changes public contract | NEAR-F01 stays Future |
| Full boolean AST across dimensions | Power users | Scope explosion (MATCH-F07) | Keep Q/H AND; body asserts OR groups only |
| text/raw/XML body as part of F04 | “Non-JSON” umbrella | Different parsers & UX | Explicit Future; this milestone = multipart only |

## Feature Dependencies

```
Multipart parse (RequestBodyReader / Parts)
    └──requires──> BodyMatchType + BodyMatcher (+ diagnose)
                       └──requires──> Studio UI + IMEX additive
                            └──enhances──> Try-match multipart sample

Panel NearMissDiagnostics (shipped v2.3)
    └──requires──> Request snapshot (shipped; optional)
                       └──enhances──> Call-log detail near-miss (F08-LOG)
```

### Dependency Notes

- **F04 engine before Studio UI:** UI without parse/match is dead config.
- **F08-LOG needs snapshot for body-aware diagnose:** Without snapshot (default off), show empty near-miss + honesty message; still can rank method/path/query/header if those fields exist on the log row.
- **F08-LOG must not touch BranchSelector:** Same invariant as v2.3 panel near-miss.
- **Multipart snapshot strategy** is a cross-cutting decision: if snapshot stores only opaque truncated bytes, log near-miss for multipart body rules will be weak until parts are represented.

## MVP Definition

### Launch With (v2.4)

- [ ] Multipart parse into structured parts (capped) on mock + evaluate paths
- [ ] Match by field name: present / equals / contains (text parts); file parts: present (+ optional filename)
- [ ] Matching Studio: configure multipart field rules + Chinese summary + help
- [ ] BodyMatcher.diagnose for multipart misses (Chinese)
- [ ] IMEX additive round-trip + fail-loud unknown type
- [ ] Call-log detail: isomorphic near-miss section (recompute; no BranchSelector change)

### Add After Validation (later)

- [ ] Richer part header matchers (Content-Type per part)
- [ ] Binary/size-class matchers with strict caps
- [ ] Try-match convenience: build multipart from field editor (not raw paste)

### Future Consideration

- [ ] MATCH-F05 OpenAPI → assert drafts
- [ ] MATCH-F07 full boolean AST
- [ ] NEAR-F01 404 body near-miss
- [ ] text/XML raw body match types

## Competitive Analysis

| Feature | WireMock | Mockoon | mock-board v2.4 |
|---------|----------|---------|-----------------|
| Multipart part name match | Yes (`aMultipart().withName`) | Partial / body-centric | **Yes (focus)** |
| Nested part body matchers | Rich | Medium | Narrow text ops |
| Near-miss journal | Distance/nearMiss API | Limited | Panel + **log detail** |
| Persist near-miss | N/A product UI | N/A | **No** (recompute) |

## Sources

- WireMock Request Matching — multipartPatterns / withMultipartRequestBody
- Codebase: `RequestBodyReader` multipart → null; `NearMissDiagnostics`; `TryMatchPanel` NearMissSection
- PROJECT.md milestone goals (F04 field-name + F08-LOG isomorphic panel)
