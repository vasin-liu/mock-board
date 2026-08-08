# Architecture Research

**Domain:** mock-board v2.4 — Multipart matching + log near-miss integration
**Researched:** 2026-08-08
**Confidence:** HIGH

## Standard Architecture

### System Overview

```
┌──────────────────────── Admin plane ────────────────────────┐
│  Matching Studio (multipart field rules)                    │
│  TryMatchService.evaluate → NearMissDiagnostics (unchanged) │
│  CallLogsPage expand → diagnose-from-log → NearMissSection  │
└────────────────────────────┬────────────────────────────────┘
                             │ DTOs / config CRUD / evaluate
┌────────────────────────────┴────────────────────────────────┐
│  Match engine                                               │
│  MatchRequest(bodySnapshot | multipartView)                 │
│  BodyMatcher (+ MULTIPART_*) ──► BranchSelector (boolean)   │
│  NearMissDiagnostics (diagnose only; never selector)        │
└────────────────────────────┬────────────────────────────────┘
                             │
┌────────────────────────────┴────────────────────────────────┐
│  Mock plane — MockDispatchFilter                            │
│  RequestBodyReader → parts-aware snapshot                   │
│  RequestSnapshotCapture (honesty for multipart/truncate)    │
└─────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Change |
|-----------|----------------|--------|
| `RequestBodyReader` | Today skips multipart (`null`) | **Modify** — parse capped parts into structured view |
| `BodySnapshot` / new `MultipartView` | Carry part names + text/filename metadata | **Extend** — keep raw opacity for non-multipart |
| `BodyMatchType` + `MockConfig.BodyRule` | Persist match config | **Extend** — additive type + field rules |
| `BodyMatcher` (+ diagnose) | Boolean match + Chinese failure details | **Modify** |
| `BranchSelector` | Live winners | **Unchanged** contract |
| `NearMissDiagnostics` | Rank runner-ups | **Reuse**; ensure multipart diagnose feeds distance |
| `TryMatchService` | Evaluate path | **Modify** — accept multipart samples / parts |
| `RequestSnapshotCapture` | Optional log body | **Modify** — multipart-aware representation + flags |
| Admin diagnose-from-log API | Recompute near-miss for a log id | **New or thin wrapper** around evaluate |
| `NearMissSection` (UI) | Render nearMisses[] | **Extract shared**; use in TryMatch + CallLogs |
| `CallLogsPage` | Expand detail | **Modify** — fetch/show near-miss |
| IMEX | schemaVersion 1 additive | **Modify** — round-trip + fail-loud |

## Recommended Project Structure

```
src/main/java/com/mockboard/
├── dispatch/
│   ├── RequestBodyReader.java          # MOD — multipart parts
│   ├── RequestSnapshotCapture.java     # MOD — multipart honesty
│   └── MockDispatchFilter.java         # mostly wiring
├── engine/matching/
│   ├── BodyMatchType.java              # MOD — new enum value(s)
│   ├── BodyMatcher.java                # MOD — match + diagnose
│   ├── NearMissDiagnostics.java        # reuse / small glue
│   └── BranchSelector.java             # DO NOT change winner logic
├── admin/
│   ├── TryMatchService.java            # MOD — multipart sample
│   └── (LogNearMissService|reuse)      # NEW thin — diagnose by log id
mock-board-ui/src/
├── components/
│   ├── NearMissSection.tsx             # NEW extract from TryMatchPanel
│   ├── TryMatchPanel.tsx               # MOD — import shared
│   ├── CallLogsPage.tsx                # MOD — near-miss block
│   └── MatchingRuleFields / Body…      # MOD — multipart rules UI
```

### Structure Rationale

- Keep multipart parsing at the **dispatch body-reader** boundary so mock + evaluate share one normalization.
- Keep near-miss **admin-only**; never call from `MockDispatchFilter` hot path (preserves v2.3 NEAR-03/04).
- Log near-miss as **read-time recompute** avoids Flyway columns for ranked diagnostics.

## Architectural Patterns

### Pattern 1: Parts-aware BodySnapshot

**What:** When Content-Type is multipart, populate a structured parts list (name, isFile, filename?, textValue?) under size/count caps; non-multipart keeps today’s raw/decoded text.
**When to use:** Always for match + diagnose + optional snapshot serialization.
**Trade-offs:** Servlet `getParts()` may consume the stream — must not also try unbounded raw read; try-match paste path may need a synthetic multipart builder.

### Pattern 2: Diagnostic recompute for logs

**What:** On CallLogs expand, admin loads snapshot (+ method/path/query/headers) and runs the same `NearMissDiagnostics.analyze` used by try-match.
**When to use:** F08-LOG isomorphic panel.
**Trade-offs:** Needs enough snapshot fidelity; without snapshot, degrade gracefully with honesty Alert.

### Pattern 3: Shared NearMissSection

**What:** One React component bound to `NearMissCandidate[]`.
**When to use:** TryMatchPanel + CallLogsPage.
**Trade-offs:** Extract testids carefully so both surfaces stay covered by Vitest.

## Data Flow

### Multipart match (live mock)

1. Request → `RequestBodyReader` → parts view  
2. `MatchRequest` → `BranchSelector` → `BodyMatcher` multipart rules  
3. Winner response / fault path unchanged  
4. Optional snapshot writer stores multipart-safe summary (not full binaries)

### Log near-miss (admin)

1. User expands log row  
2. GET log detail (snapshot fields)  
3. POST/GET diagnose-near-miss(logId) **or** client builds try-match sample from snapshot and calls evaluate  
4. Render shared `NearMissSection`  
5. Never writes near-miss into DB; never affects future dispatch

## Integration Points

| Integration | Direction | Strategy |
|-------------|-----------|----------|
| Existing JSON body types | Coexist | Multipart type only when Content-Type multipart; else existing types |
| IMEX | Additive | New type name; old runtimes fail-loud |
| Try-match live send | Compatible | Live path already hits mock plane reader |
| Panel near-miss | Reuse | Same DTO; extend diagnose for multipart failures |

## Build Order (suggested phases starting at 23)

1. **Phase 23 — Multipart engine + API model** — reader, match type, BodyMatcher, diagnose, tests, IMEX additive  
2. **Phase 24 — Matching Studio UI + try-match multipart** — field rows, summaries, evaluate samples  
3. **Phase 25 — Call-log near-miss** — shared NearMissSection, diagnose-from-log, honesty UX, Vitest

**Rationale:** Engine before UI; log near-miss last so it can consume multipart diagnose + snapshot honesty rules.

## Sources

- Codebase seams listed above
- v2.3 decisions: near-miss evaluate-only; snapshot default off; BranchSelector frozen
- WireMock multipart as behavioral reference (not embed)
