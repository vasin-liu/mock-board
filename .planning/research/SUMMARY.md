# Project Research Summary

**Project:** mock-board (第三方接口模拟与响应服务)
**Domain:** v2.4 Multipart Matching + Log Near-Miss (MATCH-F04 field-name + MATCH-F08-LOG)
**Researched:** 2026-08-08
**Confidence:** HIGH

## Executive Summary

v2.4 extends a shipped Matching Studio + panel near-miss stack — not a greenfield mock server. The critical code fact is that `RequestBodyReader` **returns `null` for `multipart/*` today**, so upload traffic cannot participate in body matching. Experts (WireMock multipartPatterns) treat **part name + per-part body matchers** as table stakes; mock-board should ship a **narrower field-first** surface (present / equals / contains / optional filename) with hard size/count caps, not full binary equality or nested WireMock-complete patterns.

Call-log near-miss should **reuse** `NearMissDiagnostics` + a shared `NearMissSection`, recomputed at read time from request snapshots — not persisted on `request_log`, and never fed into `BranchSelector` or mock-plane 404 bodies. Snapshot/multipart honesty Alerts (Phase 20 pattern) are mandatory so truncated or opaque uploads do not produce false confidence.

**Zero new dependencies** is the baseline (Servlet `Part` + existing matcher/UI). Introduce mime4j/FileUpload only if Parts parsing blocks try-match synthetic bodies after a spike.

## Key Findings

### Recommended Stack

Application-code extension on JDK 21 / Spring Boot 4.1 / React 19 / Ant Design 6. Multipart via servlet Parts; match via additive `BodyMatchType` + `BodyMatcher.diagnose`; log near-miss via admin recompute + shared NearMiss UI.

**Core technologies:**
- Servlet multipart / `Part` — replace multipart→null reader path with capped parts view
- `BodyMatcher` + IMEX fail-loud — additive config surface
- `NearMissDiagnostics` + extracted `NearMissSection` — isomorphic panel/log diagnostics
- Existing Vitest/MockMvc gates — automated-testing rule for match, diagnose, log expand

### Expected Features

**Must have (table stakes):**
- Multipart field-name matching (text ops + file presence/filename)
- Studio UI + Chinese summaries + try-match/diagnose support
- Call-log detail near-miss isomorphic with panel (recompute)

**Should have (competitive):**
- Snapshot honesty for multipart/truncated
- Shared NearMissSection (no UI drift)
- Strict part/byte caps documented

**Defer:**
- Binary file equality; MATCH-F05/F07; NEAR-F01; text/XML raw body types; persist near-miss on logs

### Architecture Approach

Parse once at `RequestBodyReader`; boolean match stays in `BranchSelector`→`BodyMatcher`; diagnostics stay admin-only. Build order: **engine → Studio/try-match → log near-miss**.

**Major components:**
1. Parts-aware body reader + BodyMatchType/BodyMatcher
2. Matching Studio multipart rules + try-match samples
3. CallLogs diagnose-from-log + shared NearMissSection

### Critical Pitfalls

1. **Silent multipart soft-miss** — must kill null-body path for multipart with tests
2. **Unbounded buffering / DoS** — caps; no full-file equality in v2.4
3. **Stream double-consume** — single Parts ownership
4. **Near-miss → selector / 404 creep** — admin-only recompute
5. **Log UI without honesty** — warn when snapshot incomplete
6. **IMEX silent drop** — fail-loud unknown types
7. **Divergent NearMiss UI** — extract shared component

## Implications for Roadmap

Suggested phases continuing after v2.3 Phase 22:

### Phase 23: Multipart Engine + Model
**Rationale:** Unblocks all UI; removes silent miss  
**Delivers:** Parse, match, diagnose, IMEX additive, caps  
**Addresses:** MATCH-F04 core  
**Avoids:** Pitfalls 1–3, 6

### Phase 24: Matching Studio + Try-match Multipart
**Rationale:** Configurability is the product surface  
**Delivers:** Field rules UI, summaries, evaluate samples  
**Addresses:** MATCH-F04 UX  
**Avoids:** Dual-path evaluate/live drift

### Phase 25: Call-log Near-Miss
**Rationale:** Depends on diagnose quality + snapshot honesty  
**Delivers:** Shared NearMissSection, diagnose-from-log, honesty Alerts  
**Addresses:** MATCH-F08-LOG  
**Avoids:** Pitfalls 4, 5, 7

**Phase ordering rationale:** Engine before UI; log diagnostics last so multipart diagnose + snapshot rules exist.

**Research flags for phases:**
- Phase 23: Likely needs short spike if servlet Parts vs raw try-match paste conflicts
- Phase 24–25: Standard patterns; reuse v2.3 near-miss/snapshot UX

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Codebase seams clear; WireMock validates need |
| Features | HIGH | Scope locked by milestone questioning |
| Architecture | HIGH | Extends known dual-port + evaluate diagnostics |
| Pitfalls | HIGH | Status-quo null multipart is a known landmine |

## Gaps to Address

- Exact `BodyRule` JSON shape for field list (design in discuss/plan Phase 23)
- Whether snapshot stores structured parts JSON vs opaque marker (affects F08-LOG body diagnose)
- Try-match UX for constructing multipart without raw binary paste (may be P2 inside Phase 24)

## Sources

- `.planning/PROJECT.md` v2.4 goals
- Code: `RequestBodyReader`, `BodyMatcher`, `NearMissDiagnostics`, `TryMatchPanel`, `CallLogsPage`
- WireMock multipart matching docs
- Prior v2.3 research decisions (BranchSelector freeze, snapshot honesty, no persist near-miss)
