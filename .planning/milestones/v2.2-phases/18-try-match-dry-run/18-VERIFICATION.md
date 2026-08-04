---
phase: 18-try-match-dry-run
verified: "2026-08-03T08:15:00Z"
status: passed
score: 10/10 must-haves verified; human UAT passed after NPE gap fixes
behavior_unverified: 0
overrides_applied: 0
---

# Phase 18: Try-match / dry-run Verification Report

**Phase Goal:** Users can evaluate-only try-match against draft or saved endpoint config via pasted sample or call-log seed, seeing predicted hit branch and attribution without mock-plane side effects
**Verified:** 2026-08-01T08:15:00Z
**Status:** human_needed (layout density only)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | User pastes sample request and runs try-match (ROADMAP SC1 / TRY-01) | ✓ VERIFIED | TryMatchPanel paste/run; tryMatch.ts POST; Vitest + TryMatchApiTest |
| 2 | Prefers unsaved drawer draft when present (ROADMAP SC2 / TRY-02) | ✓ VERIFIED | EndpointDrawer `getDraftConfig` + `isDraftPreferred`; draft scope tests |
| 3 | Result shows hit branch / miss/default + AttributionPayload (ROADMAP SC3 / TRY-03) | ✓ VERIFIED | Panel result region; service returns AttributionBuilder payload |
| 4 | Log seed method+path + incomplete warning (ROADMAP SC4 / TRY-04) | ✓ VERIFIED | try-match-log-seed + warning Alert; Vitest 18-05 |
| 5 | No mock-plane send, no log write, no fault delay side effects (ROADMAP SC5 / TRY-05) | ✓ VERIFIED | TryMatchService match-only; `tryMatch_doesNotWriteRequestLog`; no MockDispatch |
| 6 | Shared EndpointIndexer for draft/live parity (D-03) | ✓ VERIFIED | EndpointIndexer + RouteRegistry.rebuild; EndpointIndexerTest 5/5 |
| 7 | POST `/api/endpoints/try-match` collection API (D-01) | ✓ VERIFIED | TryMatchController + tryMatch.ts |
| 8 | Locked title + `try-match-panel` preserved (D-10) | ✓ VERIFIED | TryMatchPanel + STUDIO Vitest |
| 9 | No Flyway / RequestLog snapshot (D-09 / TRY-F01 deferred) | ✓ VERIFIED | 18-05 commit UI-only; no migrations |
| 10 | Zero new npm/Maven deps (D-11) | ✓ VERIFIED | Thin tryMatch.ts client only |

**Score:** 10/10 automated truths verified

### Deferred Items

| Item | Disposition |
|------|-------------|
| TRY-F01 request snapshots on call logs | Future (honest partial seed) |
| MATCH-F06 live send from panel | Out of v2.2 |
| OR assert groups | Phase 19 |

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `EndpointIndexer.java` | Shared compile path | ✓ VERIFIED | Used by RouteRegistry + TryMatchService |
| `TryMatchService.java` / DTOs / Controller | Match-only dry-run | ✓ VERIFIED | |
| `TryMatchApiTest` / `TryMatchServiceTest` / `EndpointIndexerTest` | Parity + no log write | ✓ VERIFIED | 5+6+6 green (2026-08-01) |
| `tryMatch.ts` | Thin POST client | ✓ VERIFIED | |
| `TryMatchPanel.tsx` | Paste/run/seed/result | ✓ VERIFIED | |
| `EndpointDrawer.tsx` | Draft props wiring | ✓ VERIFIED | getDraftConfig / endpointId |

### Key Link Verification

| From | To | Via | Status |
|------|----|-----|--------|
| TryMatchPanel run | POST try-match | tryMatch.ts | ✓ WIRED |
| EndpointDrawer Form | draft scope | getDraftConfig → buildConfig | ✓ WIRED |
| Log seed | GET /api/logs | listLogs({ endpointId }) | ✓ WIRED |
| Incomplete seed | UI-SPEC Alert | try-match-log-seed-warning | ✓ WIRED |
| Dry-run match | RoutingTable / BranchSelector | TryMatchService | ✓ WIRED |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Backend try-match suite | `mvn -Dtest=EndpointIndexerTest,TryMatchServiceTest,TryMatchApiTest test` | 5+6+6, failures=0 | ✓ PASS |
| FE panel + drawer | `vitest run TryMatchPanel.test.tsx EndpointDrawer.test.tsx` | **50 passed** | ✓ PASS |

## Human Verification

| # | Item | Why human | Instructions |
|---|------|-----------|--------------|
| 1 | Visual density + try-match header EXACT flow | Layout + functional UAT | Open edit drawer → 试匹配; also branch header EXACT + sample header |

**Result:** passed (2026-08-03). Initial failure (NPE on EXACT null value + null branch name) fixed and retested — user confirmed pass.

## Gaps

None open. Prior try-match header NPE gap resolved (HeaderMatcher/QueryMatcher EXACT, resolveBranchName, buildHeaderRules).

## Next Action

Phase 18 verification complete — proceed to Phase 19 (OR assert groups).
