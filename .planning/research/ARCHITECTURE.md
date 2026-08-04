# Architecture Research

**Domain:** mock-board v2.3 — Matching Debug Depth (confirmed live send + panel near-miss + request snapshot)
**Researched:** 2026-08-04
**Confidence:** HIGH (grounded in shipped v2.2 try-match / dispatch / log code + PROJECT.md v2.3 locks)

> Milestone-scoped research. Dual-port admin/mock isolation, immutable `RoutingTable`, `matchContext`, and evaluate-only try-match remain the baseline. This document answers: how **confirmed live send (MATCH-F06)**, **panel near-miss diagnostics (MATCH-F08)**, and **request snapshots (TRY-F01)** integrate — new vs modified components — data flows — and a dependency-aware build order starting at **Phase 20**.

## Standard Architecture

### System Overview (v2.3 delta)

```
┌──────────────────── Admin SPA (Matching Studio Try-match Tab) ────────────────────┐
│  TryMatchPanel                                                                     │
│    [Evaluate] ──► POST /api/endpoints/try-match          (dry-run; default)        │
│    [真发] + Modal confirm ──► POST .../try-match/live    (NEW; intentional side FX)│
│    Result: hit attribution + nearMisses[] (NEW, panel-only)                        │
│    Log seed: GET /api/logs → sample (body/query/headers when snapshot present)     │
└───────────┬───────────────────────────────┬──────────────────────────┬────────────┘
            │ evaluate                      │ confirmed live           │ seed
            ▼                               ▼                          ▼
┌──────────────── CONTROL PLANE (server.port) ──────────────────────────────────────┐
│  TryMatchController / TryMatchService                                              │
│    evaluate: MatchRequest → scoped RoutingTable.matchContext                       │
│              + NearMissDiagnostics (NEW) → ranked nearMisses + failed asserts      │
│    liveSend: confirm gate → RestClient → 127.0.0.1:mock.port (RECOMMENDED)         │
│              (same MockDispatchFilter path as real clients)                        │
│  RequestLogController/Service — expose optional requestSnapshot on log DTOs        │
└───────────────────────────────────────────┬────────────────────────────────────────┘
                                            │ loopback HTTP (live send only)
                                            ▼
┌──────────────── MOCK PLANE (mock.port) — unchanged entry contract ────────────────┐
│  MockDispatchFilter                                                                │
│    BodySnapshot → MatchRequest → RoutingTable.matchContext                         │
│    render / DelayScheduler / ExtendedFaultExecutor                                 │
│    finalizeLog → CallLogEvent (+ request snapshot fields, NEW) → RequestLogWriter  │
└────────────────────────────────────────────────────────────────────────────────────┘
```

**Locked product constraints (PROJECT.md v2.3):**
- Default try-match stays evaluate-only (no accidental side effects)
- Confirmed「真发」hits **this service’s mock plane** (writes logs; may delay/fault/script)
- Near-miss + failed assert summaries are **panel-only** (not persisted on `request_log`)
- Request snapshot on call logs is **optional/truncated** (body ceiling e.g. 64KB)
- Out: MATCH-F04/F05/F07; log-detail near-miss; multipart; boolean AST

### Shipped seams this milestone extends

| Seam | v2.2 behavior | v2.3 pressure |
|------|---------------|---------------|
| `TryMatchService.evaluate` | `matchContext` only; empty `warnings`; **no** dispatch / log | Enrich response with `nearMisses`; keep side-effect-free |
| `TryMatchController` | Single `POST /try-match` | Add confirmed live-send endpoint (or flag with hard confirm) |
| `MockDispatchFilter` | Port-gated; `finalizeLog` without body/query/header payload | Populate snapshot from in-memory `MatchRequest` |
| `RequestLog` / `CallLogEvent` | method/path/sizes/attribution only (D-02–D-04 historically) | Additive snapshot columns; revise “never store body” for opt-in debug |
| `TryMatchPanel` log seed | method+path only + warning (honest partial) | Prefer full sample when snapshot present |
| Dual-port isolation | Admin never enters filter on `server.port` | Live send must **not** collapse planes; loopback to `mock.port` or careful internal core |

## Component Responsibilities

| Component | Responsibility | v2.3 change |
|-----------|----------------|-------------|
| `TryMatchPanel` | Paste/seed, evaluate CTA, result display | **Modify** — near-miss list UI; confirm Modal + live-send CTA; seed from snapshot |
| `tryMatch.ts` | Admin client | **Modify** — `nearMisses` types; `postTryMatchLive` (or confirm flag) |
| `logs.ts` / `CallLogsPage` | Log list/detail | **Modify** — optional snapshot fields; seed helper; do **not** render near-miss |
| `TryMatchController` | Admin HTTP | **Modify** — live-send route with confirm gate |
| `TryMatchService` | Evaluate orchestration | **Modify** — call near-miss diagnostics; optional live-send orchestrator |
| `TryMatchLiveSender` (NEW) | Confirmed outbound (or internal) mock hit | **New** — confirm validation, loopback client, map response |
| `NearMissDiagnostics` (NEW) | Rank near-misses + failed asserts for scoped table | **New** — evaluate-only; never used by dispatch hot path |
| `BranchDiagnostics` / matcher explain helpers | Per-dimension fail reasons | **New or extend** `QueryMatcher`/`HeaderMatcher`/`BodyMatcher` |
| `BodyMatcher` | Body boolean match | **Modify** — add diagnose/explain for `JSON_ASSERT` (and other types) without changing live boolean semantics |
| `BranchSelector` / `RoutingTable` | Winner selection | **Unchanged** winner path; diagnostics walks losers separately |
| `AttributionBuilder` | Hit / static miss narratives | **Mostly unchanged**; near-miss uses separate DTOs (do not overload attribution JSON on logs) |
| `MockDispatchFilter` | Live dispatch + log enqueue | **Modify** — pass snapshot into `CallLogEvent` |
| `CallLogEvent` / `RequestLog` / writer / DTOs | Persist + expose logs | **Modify** — additive snapshot fields |
| Flyway `V5__request_log_snapshot.sql` (NEW) | Schema | **New** — nullable JSON/text columns |
| `EndpointIndexer` / `RouteRegistry` | Index + snapshot swap | **Unchanged** |
| IMEX / OpenAPI | Config package | **Passthrough** — snapshots are runtime logs, not IMEX |

## Recommended Project Structure

```
src/main/resources/db/migration/
└── V5__request_log_snapshot.sql          # NEW — truncated body + query/headers JSON

src/main/java/com/mockboard/
├── admin/
│   ├── TryMatchController.java           # MOD — + live-send endpoint
│   ├── TryMatchService.java              # MOD — near-miss; delegate live send
│   ├── TryMatchLiveSender.java           # NEW — confirm + loopback to mock.port
│   ├── RequestLogController.java         # unchanged routes; richer DTO
│   ├── RequestLogService.java            # MOD — map snapshot
│   └── dto/
│       ├── TryMatchRequest.java          # MOD optional — live confirm fields if shared
│       ├── TryMatchResponse.java         # MOD — nearMisses[]
│       ├── TryMatchLiveRequest.java      # NEW — sample + confirm + scope limits
│       ├── TryMatchLiveResponse.java     # NEW — status/body preview/logId/warnings
│       ├── NearMissCandidate.java        # NEW — branch meta + fail reasons
│       ├── FailedAssertDetail.java       # NEW — path/op/expected/actual/groupIndex
│       └── RequestLogResponse.java       # MOD — requestSnapshot
├── domain/RequestLog.java                # MOD — snapshot columns
├── dispatch/
│   ├── MockDispatchFilter.java           # MOD — snapshot into CallLogEvent
│   └── MockDispatchFilterConfig.java     # MOD — snapshot size/enable props
├── engine/matching/
│   ├── BodyMatcher.java                  # MOD — diagnoseJsonAssert (etc.)
│   ├── QueryMatcher.java                 # MOD — optional failed-rule list
│   ├── HeaderMatcher.java                # MOD — optional failed-rule list
│   └── NearMissDiagnostics.java          # NEW — rank + assemble panel DTOs
└── logging/
    ├── CallLogEvent.java                 # MOD — snapshot payload fields
    ├── RequestLogWriter.java             # MOD — persist snapshot
    └── AttributionBuilder.java           # leave hit path alone

mock-board-ui/src/
├── components/TryMatchPanel.tsx          # MOD — near-miss + confirm live send
├── components/CallLogsPage.tsx           # MOD — show/copy snapshot if present
├── api/tryMatch.ts                       # MOD
└── api/logs.ts                           # MOD — RequestSnapshot type
```

### Structure Rationale

- **Snapshot before near-miss/live:** honest log seed unblocks realistic try-match samples for assert-heavy branches; live send and near-miss both benefit from the same sample shape.
- **Near-miss stays on evaluate path:** dispatch must remain boolean + fast; diagnostics are admin-only cost.
- **Live send as loopback to mock.port:** reuses the real filter (delay/fault/script/log) without extracting a parallel “internal dispatch” that can drift from `MockDispatchFilter`.

## Architectural Patterns

### Pattern 1: Additive request snapshot on call logs (TRY-F01)

**What:** Persist a truncated, redacted copy of the inbound mock-plane request alongside existing size/attribution fields so Studio can one-click seed try-match samples.

**When to use:** Every mock-plane `finalizeLog` when snapshot capture is enabled (recommend **on by default** for team LAN product; allow `mock.logs.snapshot-enabled=false` for stricter deployments).

**Schema (opinionated):**

```sql
-- V5__request_log_snapshot.sql
ALTER TABLE request_log ADD COLUMN request_query_json JSONB;
ALTER TABLE request_log ADD COLUMN request_headers_json JSONB;
ALTER TABLE request_log ADD COLUMN request_body_text CLOB;          -- H2; TEXT/CLOB portable via Flyway
ALTER TABLE request_log ADD COLUMN request_snapshot_truncated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE request_log ADD COLUMN request_snapshot_present BOOLEAN NOT NULL DEFAULT FALSE;
```

Wire as nullable JSON maps + truncated UTF-8 body string (cap **64 KiB** via `mock.logs.snapshot-body-max-bytes`, independent of matching’s 1 MiB buffer). Mark `requestBodyTruncated` (existing) for matching truncation; use `requestSnapshotTruncated` when stored text was cut for persistence.

**Redaction (required):** strip or replace `Authorization`, `Cookie`, `Set-Cookie`, and configurable extras before enqueue. Body is not scanned for secrets in v2.3 (team LAN assumption); document residual risk.

**Trade-offs:**
- Pros: completes Phase 18’s honest-partial seed; no second store; replay asserts/query/header rules.
- Cons: DB growth under retention; privacy shift vs v1 D-02–D-04 — treat as deliberate product decision, not silent drift.

**Capture point:** `MockDispatchFilter.finalizeLog` already holds `MatchRequest` (query/headers/`BodySnapshot`). Extend `CallLogEvent` there — do **not** re-read the servlet body.

### Pattern 2: Evaluate-path near-miss diagnostics (MATCH-F08)

**What:** After (or instead of solely) computing the winner via `matchContext`, walk **non-winning enabled non-default** branches on the same scoped `RoutingTable` / endpoint and return ranked “almost matched” candidates with per-dimension failure summaries for the panel.

**When to use:** Only `TryMatchService.evaluate` (and optionally live-send **preview** if desired). Never enqueue into `RequestLog.attribution`. Never run on the mock-plane hot path.

**Ranking (opinionated):**

```
distance = count(failed query rules)
         + count(failed header rules)
         + count(failed body asserts or body-rule fail as 1)
         − ε * BranchScorer.specificityScore(branch)   // prefer richer rules when tied
then sort ascending distance, then BRANCH_ORDER
cap K = 5 candidates
```

For `JSON_ASSERT` groups: report **best group’s** failed asserts (the group with fewest failures), and note OR semantics in copy (“组间或：最接近的一组仍失败 …”). Do not dump every group unless K-budget allows a single “all groups failed” summary line.

**Diagnose API shape (engine):**

```java
// BodyMatcher — additive; boolean matches() unchanged for dispatch
static List<FailedAssertDetail> diagnoseJsonAssert(BodyRule rule, BodySnapshot snap, ObjectMapper om);
```

`QueryMatcher` / `HeaderMatcher`: add `failedRules(...)` that reuses the same compile artifacts as `matches`.

**Response enrichment:**

```json
{
  "matched": false,
  "attribution": { "explanation": "无接口匹配 ..." },
  "nearMisses": [
    {
      "endpointId": "...",
      "branchId": "vip",
      "branchName": "VIP",
      "branchListIndex": 0,
      "distance": 1,
      "failedQuery": ["query channel equals wx"],
      "failedHeader": [],
      "failedBody": [{ "groupIndex": 0, "path": "$.status", "op": "EQ", "expected": "FAIL", "actual": "OK" }]
    }
  ],
  "warnings": []
}
```

On **hit**, still return nearMisses for runner-up branches (useful “why didn’t the VIP branch win?”). Cap always.

**Trade-offs:**
- Pros: reuses compiled rules; panel-only keeps log schema clean; no dispatch latency hit.
- Cons: must not silently change winner selection; diagnose paths must stay semantically identical to boolean matchers (shared `evalOne`).

### Pattern 3: Confirmed live send via mock-port loopback (MATCH-F06)

**What:** After explicit UI + server confirmation, send the sample as a real HTTP request to `127.0.0.1:{mock.port}` so it traverses `MockDispatchFilter` identically to an external client (match → render/script → delay/fault → `RequestLogWriter`).

**When to use:** User clicks「真发」and confirms a Modal that lists side effects (写调用日志 / 可能延迟或扩展故障 / 执行脚本或模板).

**Why loopback over extracting internal dispatch:**
- Filter already owns async delay, extended faults, template/script, and logging.
- Extracting `MockDispatchCore` duplicates servlet/`AsyncContext` concerns and risks parity bugs.
- Admin plane stays free of mock-path swallowing (dual-port invariant preserved).

**Contract (opinionated):**

```http
POST /api/endpoints/try-match/live
{
  "confirm": true,
  "sample": { "method", "path", "query", "headers", "body" },
  "timeoutMs": 5000
}
```

Rules:
1. `confirm !== true` → `400` ProblemDetail (server-side gate; UI Modal alone is insufficient).
2. Scope: **live registry only**. Reject `scope=draft` for live send (draft is not on mock plane). If drawer has unsaved dirty state, UI warns “真发打到已保存配置，不包含未保存草稿”.
3. Build URL from sample path + query; forward method/headers/body via `RestClient`/`HttpClient` to localhost mock port.
4. Bound wait (`timeoutMs` capped, e.g. ≤ 30s); on delay/fault beyond timeout return partial diagnostic + warning (log row may still appear asynchronously).
5. Response: status, content-type, body preview (truncate), duration, optional `requestLogId` if synchronously discoverable — prefer “poll latest log by method/path/time window” only as soft hint, not hard dependency.
6. Default Evaluate button remains the primary CTA; live send is secondary destructive-styled control.

**Anti-pattern avoided:** Browser direct `fetch('http://host:8081/...')` from the SPA — CORS, mixed auth, and wrong host in remote team deploys. Server loopback keeps “本服务 mock 面” precise.

**Trade-offs:**
- Pros: true side effects; one code path; easy parity ITs (`TryMatchLiveApiTest` + existing `MockDispatchIT` harness).
- Cons: needs mock connector up; localhost-only assumption (document; do not open arbitrary SSRF — host fixed to loopback).

### Pattern 4: Keep evaluate / live / snapshot concerns separated

| Concern | Writes `request_log` | Runs delay/fault/script | Returns nearMisses | Uses draft scope |
|---------|----------------------|-------------------------|--------------------|------------------|
| Evaluate (default) | No | No | Yes | Yes |
| Confirmed live send | Yes (via mock plane) | Yes | Optional pre-check only | No (live only) |
| Snapshot capture | N/A (enrichment on write) | N/A | No | N/A |

## Data Flow

### A. Evaluate + near-miss (panel default)

```
TryMatchPanel sample
    → POST /api/endpoints/try-match
    → TryMatchService.buildMatchRequest + resolveTable(draft|endpoint|live)
    → RoutingTable.matchContext → winner AttributionBuilder
    → NearMissDiagnostics.analyze(scoped endpoints, request, winner?)
    → TryMatchResponse { matched, attribution, nearMisses, warnings }
    → Panel result + Near-miss list
```

No `MockDispatchFilter`, no `RequestLogWriter`.

### B. Request snapshot on live traffic

```
Client → mock.port
    → MockDispatchFilter (BodySnapshot + MatchRequest)
    → match / render / fault
    → finalizeLog:
         AttributionBuilder + snapshot(redacted query/headers/body≤64KB)
    → CallLogEvent → RequestLogWriter → request_log
    → Admin GET /api/logs → RequestLogResponse.requestSnapshot?
    → TryMatchPanel seed fills sample.body/query/headers when present
```

### C. Confirmed live send

```
TryMatchPanel Modal confirm
    → POST /api/endpoints/try-match/live { confirm:true, sample }
    → TryMatchLiveSender
         validate confirm + loopback-only URL
         RestClient → 127.0.0.1:mock.port + sample
    → MockDispatchFilter (full path B)
    → LiveResponse { status, bodyPreview, warnings }
    → Panel shows live result; Call Logs refresh may show new row (+ snapshot)
```

### Key data flows (summary)

1. **Snapshot storage feeds seed:** TRY-F01 unlocks full MATCH-F01 replay; evaluate/near-miss quality jumps for body asserts.
2. **Near-miss is pure function of MatchRequest + IndexedEndpoint:** no persistence; safe to evolve DTO without Flyway.
3. **Live send is intentional mock-plane traffic:** must not be callable from evaluate endpoint without confirm.

## Scaling Considerations

| Scale | Architecture adjustments |
|-------|--------------------------|
| Solo / small team LAN | Snapshot on + 64KB body; retention 10k rows OK |
| Busy shared mock server | Cap snapshot body; consider `snapshot-enabled` per deploy; near-miss K=5 keeps admin CPU bounded |
| Very high RPS mock plane | Keep diagnostics **off** dispatch path (already); snapshot enqueue cost = larger queue payloads — monitor `RequestLogWriter` drops |

### Scaling priorities

1. **First bottleneck:** Log row size × retention (snapshot text) — truncate aggressively; retention already enforced.
2. **Second bottleneck:** Near-miss diagnose on large branch lists — cap candidates early; only enabled non-default branches on scoped endpoint (draft/endpoint scopes are naturally small).

## Anti-Patterns

### Anti-Pattern 1: Live send without server-side confirm

**What people do:** UI Modal only; `POST /try-match` gains `execute:true`.
**Why it's wrong:** Shared-server foot-gun; scripts/automation can trigger faults/logs accidentally; violates “default dry-run”.
**Do this instead:** Separate `/try-match/live` (or dedicated field) requiring `confirm:true`; UI Modal + API gate.

### Anti-Pattern 2: Extract parallel internal dispatcher for “convenience”

**What people do:** Copy `MockDispatchFilter` logic into `TryMatchService` to avoid HTTP.
**Why it's wrong:** Dual maintenance; async/fault parity breaks; tests diverge.
**Do this instead:** Loopback to `mock.port`. Revisit extract only if loopback is proven impossible in deploy topology.

### Anti-Pattern 3: Persist near-miss on `request_log`

**What people do:** Stuff near-miss arrays into `attribution` JSONB.
**Why it's wrong:** Out of v2.3 scope; bloats every live request; confuses Call Logs UX.
**Do this instead:** Panel-only `TryMatchResponse.nearMisses`.

### Anti-Pattern 4: Changing boolean matcher semantics for diagnostics

**What people do:** Soften `JSON_ASSERT` fail-fast or change OR short-circuit while adding explain.
**Why it's wrong:** Live vs try-match drift; Phase 13/19 locks break.
**Do this instead:** Shared `evalOne`; diagnose collects failures without altering `matches()` return.

### Anti-Pattern 5: Live-send of unsaved draft as if it were mock-plane truth

**What people do:** Ephemeral draft table dispatch without rebuild.
**Why it's wrong:** Mock plane only serves `RouteRegistry.current()`; user thinks they tested draft but production traffic differs.
**Do this instead:** Live send = saved live table only; prompt Save first; evaluate remains the draft tool.

### Anti-Pattern 6: Snapshot without redaction / unbounded body

**What people do:** Store full 1 MiB matching buffer + raw Authorization.
**Why it's wrong:** Credential leakage in shared DB; retention blowups.
**Do this instead:** 64KB cap + header denylist; independent config key.

## Integration Points

### Internal boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| Try-match evaluate ↔ `RoutingTable.matchContext` | In-process | Unchanged winner path |
| Try-match evaluate ↔ `NearMissDiagnostics` | In-process | After/alongside winner; scoped table only |
| Try-match live ↔ mock plane | HTTP loopback | Fixed host `127.0.0.1`; port from `mock.port` |
| Dispatch ↔ `RequestLogWriter` | `CallLogEvent` queue | Additive snapshot fields on same event |
| Admin logs API ↔ TryMatchPanel seed | REST | Prefer snapshot when `requestSnapshotPresent` |
| Dual-port | Port check in filter | Live send must target mock port, never admin routes |

### Config knobs (suggested)

| Property | Default | Purpose |
|----------|---------|---------|
| `mock.logs.snapshot-enabled` | `true` | Master switch for capture |
| `mock.logs.snapshot-body-max-bytes` | `65536` | Persist ceiling |
| `mock.try-match.live-timeout-ms` | `5000` | Loopback wait cap |
| `mock.try-match.near-miss-limit` | `5` | Panel candidate cap |

### External services

None new. No WireMock/MockServer embedding. No browser→mock CORS dependency.

## Suggested Build Order (Phases)

Dependency chain (matches orchestrator hint):

```
TRY-F01 snapshot storage
    → improves seed → strengthens near-miss realism
MATCH-F08 near-miss evaluate enrichment
    → panel debug without side effects
MATCH-F06 confirmed live send
    → last: intentional side effects; benefits from snapshot on resulting logs
```

| Phase | Theme | Deliverables | New | Modified | Depends on |
|-------|-------|--------------|-----|----------|------------|
| **20** | Request snapshot | Flyway V5; entity/event/writer/DTO; dispatch capture + redaction; UI seed uses snapshot; ITs | `V5__…`, snapshot DTO fields | `RequestLog*`, `CallLogEvent`, `MockDispatchFilter`, `logs.ts`, `TryMatchPanel` seed | — |
| **21** | Panel near-miss | Diagnose helpers; `NearMissDiagnostics`; enrich `TryMatchResponse`; panel list + copy; Vitest + service tests | `NearMissDiagnostics`, near-miss DTOs | `BodyMatcher` (+ Q/H diagnose), `TryMatchService`, `TryMatchPanel`, `tryMatch.ts` | Phase 20 optional but **recommended** (better fixtures); can start engine work in parallel after snapshot schema lands |
| **22** | Confirmed live send | `/try-match/live` + confirm gate; `TryMatchLiveSender` loopback; Modal UX; parity IT vs mock.port; docs for side effects | `TryMatchLiveSender`, live DTOs | `TryMatchController`, `TryMatchPanel`, `tryMatch.ts` | Phase 20 (log proof); Phase 21 nice-to-have for pre-send evaluate |

**Ordering rationale:**
1. Snapshot is foundational storage + seed honesty; unblocks accurate assert debugging without any side-effect UX risk.
2. Near-miss is still evaluate-only — ship next so Studio debug value lands before introducing destructive CTA.
3. Live send last — highest product/security risk; reuses snapshot-backed logs for verification; must not regress default dry-run.

**Do not** implement live send by mutating `POST /try-match` without a confirm gate. **Do not** write near-miss into Flyway/log rows in this milestone.

## Open Questions (defer to phase CONTEXT)

- Exact snapshot JSON column types for H2 `MODE=PostgreSQL` vs PG (follow existing `jsonb` + `FORMAT JSON` placeholder pattern from V3).
- Whether Call Logs detail shows body viewer in v2.3 or only enables try-match seed (recommend: seed + collapsible detail, no near-miss).
- Live-send response body preview size vs script `max-output-bytes`.
- Whether evaluate should auto-include nearMisses always or only when `includeNearMisses=true` (recommend **always**, K-capped — simpler UI).

## Sources

- Shipped code: `TryMatchService`, `TryMatchController`, `TryMatchResponse`/`Request`, `RoutingTable.matchContext`, `BranchSelector`, `BodyMatcher`, `MockDispatchFilter.finalizeLog`, `CallLogEvent`, `RequestLog`, `RequestLogWriter`, `AttributionBuilder`, `TryMatchPanel` / `tryMatch.ts`, `V3__request_log.sql`
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth goals & out-of-scope
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-RESEARCH.md` — evaluate-only locks; MATCH-F06/TRY-F01 deferred notes
- Prior `.planning/research/ARCHITECTURE.md` (v2.2) — Pattern 1 dry-run; Pattern 4 log seed ≠ live send (superseded in part by v2.3 live-send pattern)

---
*Architecture research for: mock-board v2.3 Matching Debug Depth*
*Researched: 2026-08-04*
*Confidence: HIGH*
