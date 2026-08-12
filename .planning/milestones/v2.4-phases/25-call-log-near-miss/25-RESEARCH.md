# Phase 25: Call-log Near-Miss - Research

**Researched:** 2026-08-12
**Domain:** Call-log detail near-miss isomorphic with try-match panel (LOGN-01, LOGN-02, LOGN-03)
**Confidence:** HIGH (engine/UI seams verified in codebase; Phase 20/21/23/24 locks clear); MEDIUM (exact honesty wire shape + multipart-opaque Chinese copy — Claude discretion)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

### Shared UI (LOGN-01)
- **D-01:** Extract `NearMissSection` from `TryMatchPanel` into a shared module (e.g. `components/NearMissSection.tsx` or `matching/NearMissSection.tsx`) bound to the existing `NearMissCandidate[]` wire shape. **TryMatchPanel and CallLogsPage both import the same component** — no duplicated List markup (Pitfall 7).
- **D-02:** Preserve try-match presentation contracts: section title「接近命中的分支」, branch label + `#branchListIndex`, failed query/header/body lines from **server summaries** (hide diagnostic `distance` in UI). Call-log mount uses a distinct `data-testid` root (e.g. `log-near-misses`) wrapping the shared section so tests can target both surfaces without conflicting ids.
- **D-03:** Move / share Vitest coverage so isomorphic render cases live with the shared component; TryMatchPanel tests keep integration smoke; CallLogsPage tests assert expand → section + honesty.

### Recompute path (LOGN-02)
- **D-04:** Near-miss is **computed at read time on expand** (lazy). **Do not** add Flyway columns or store ranked near-miss on `request_log`. Default-off snapshot remains valid: expand still works with honesty + best-effort dims.
- **D-05:** Prefer an **admin diagnose-from-log** endpoint (e.g. `GET/POST /api/logs/{id}/near-miss` or under existing logs controller) that: loads the log row + snapshot fields → builds a match sample/`MatchRequest`/`BodySnapshot` → runs existing `NearMissDiagnostics.analyze` against the **current** routing table for that endpoint — returns the same `nearMisses[]` (+ honesty metadata) as try-match. Client must **not** invent ranking in React.
- **D-06:** **Never** call `BranchSelector` for a new winner; **never** import `NearMissDiagnostics` into `MockDispatchFilter` / mock hot path. Winner on the log row stays the historical attribution; near-miss is diagnostic only against **current** config (document that config drift after the call can change runner-ups — acceptable for v2.4 MVP).
- **D-07:** Reuse try-match K budget / ranking already in `NearMissDiagnostics` (K=5 unless a dedicated yml key already exists for try-match — prefer one shared limit). No new ranking algorithm.

### Snapshot → sample reconstruction
- **D-08:** Build evaluate-equivalent body from snapshot:
  - Non-multipart: `requestBodyText` + Content-Type header → string `BodySnapshot` (same as try-match string path).
  - Multipart: parse Phase 23 multipart-safe summary JSON (`kind=multipart`, parts name/file/filename/text) into `BodySnapshot.MultipartPartView` list — **never** treat raw boundary text as CONTAINS body. Overflow / honestyTruncated in summary → set honesty flags for UI.
- **D-09:** Method/path/query/headers come from the log row + snapshot columns (redacted headers as stored). Missing snapshot → still allow method/path (+ any always-on log fields) for Q/H ranking where possible; body diagnose omitted/empty with honesty.

### Honesty warnings (LOGN-03)
- **D-10:** Call-log expand shows a **Chinese Ant Design Alert** (Phase 20 seed-warning tone) when diagnosis is incomplete, including at least:
  - Snapshot **absent** / `requestSnapshotPresent=false` (or completeness METHOD_PATH_ONLY)
  - Snapshot **truncated** (`requestSnapshotTruncated` / BODY_PARTIAL)
  - **Multipart opaque / overflow / summary-only** (multipart `kind` with overflow, or file-only parts that cannot reconstruct text equality) — warn that body field diagnose may be incomplete
- **D-11:** Honesty Alert **must not** imply a complete body diagnosis. Near-miss list may still render for available dimensions (Q/H / partial body). Empty near-miss + honesty Alert alone is valid when no candidates or no usable dims.
- **D-12:** Prefer reusing/extending Phase 20 `seedCompleteness` / `warnings[]` **or** an additive `nearMissHonesty` / `warnings[]` on the diagnose-from-log response — planner picks the thinner wire; Chinese copy must stay operator-honest.

### Testing & deps
- **D-13:** Required automated coverage: (1) shared NearMissSection Vitest; (2) CallLogs expand fetches diagnose + renders isomorphic section; (3) honesty Alert when snapshot missing/truncated/multipart-opaque; (4) backend: diagnose-from-log returns nearMisses without writing near-miss columns and without invoking BranchSelector as winner; (5) regression: try-match evaluate near-miss still green. Zero new Maven/npm deps.

### Claude's Discretion
- Exact admin route path and whether GET vs POST.
- Whether CallLogs caches near-miss per expanded row or refetch every expand.
- Exact Chinese Alert strings (must cover absent / truncated / multipart-opaque).
- File placement of shared `NearMissSection`.
- How aggressively multipart summary JSON maps to EQUALS text parts vs PRESENT-only for file parts.

### Deferred Ideas (OUT OF SCOPE)
- Persist near-miss on `request_log` → LOGN-F01 Future (rejected for v2.4)
- Always-on near-miss in mock 404 bodies → NEAR-F01 Future
- Historical config versioning for “near-miss as of request time” → Future
- FILENAME_CONTAINS / richer file matchers → Future
- Body field-level redaction beyond header denylist → Future
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| LOGN-01 | Call-log detail shows near-miss isomorphic with the try-match panel (shared UI component) | Extract `NearMissSection`; both surfaces import it; same `NearMissCandidate[]` render contract; distinct call-log `data-testid` wrapper |
| LOGN-02 | Near-miss is recomputed on expand (not persisted on `request_log`) and never changes `BranchSelector` / live winners | Admin diagnose-from-log → `NearMissDiagnostics.analyze`; lazy on expand; no Flyway near-miss columns; historical `branchId` on log row untouched |
| LOGN-03 | When snapshot is missing, truncated, or multipart-opaque, UI shows an honesty warning instead of implying a complete diagnosis | Chinese Alert on expand; honesty metadata from diagnose response; best-effort Q/H (+ partial body) still allowed |
</phase_requirements>

## Summary

Phase 21 shipped panel-only near-miss (`NearMissDiagnostics` + inline `NearMissSection` in `TryMatchPanel`). Phase 20 shipped optional request snapshots + CallLogs expand detail. Phase 23 shipped multipart-safe snapshot summary JSON in `request_body_text` (`kind=multipart`). Phase 24 completed Studio/try-match multipart and **explicitly deferred** shared NearMiss extract + CallLogs near-miss here. [CITED: `24-CONTEXT.md` D-12; `25-CONTEXT.md`] [VERIFIED: codebase]

The status-quo landmines for planners:

1. **`NearMissSection` is still a private function inside `TryMatchPanel.tsx`** — CallLogs has no near-miss UI; duplicating List markup would fail LOGN-01 / Pitfall 7. [VERIFIED: `TryMatchPanel.tsx` L285–353]
2. **`TryMatchService.diagnoseNearMisses` is currently the sole call site** for `NearMissDiagnostics` — CallLogs needs a second admin path that reconstructs `MatchRequest` from the log, not a client-side evaluate sample builder. [VERIFIED: `TryMatchService.java` L141–158]
3. **Snapshot default-off is common** — expand without honesty Alert would look like “no near misses” and lie (Pitfall 5). Multipart bodies store **summary JSON**, not MIME — treating `requestBodyText` as string CONTAINS body would corrupt diagnose. [VERIFIED: `RequestSnapshotCapture.java` L57–132; `RequestLogResponse` seed warnings]

**Primary recommendation:** Extract shared `NearMissSection` first (Pitfall 7). Add thin admin `GET /api/logs/{id}/near-miss` that loads the log → builds `MatchRequest`/`BodySnapshot` (multipart summary → `MultipartPartView`) → `NearMissDiagnostics.analyze` against **current** endpoint routing table with K from `mock.try-match.near-miss-limit` (default 5) → returns `nearMisses[]` + honesty `warnings[]`. Wire CallLogs expand lazy fetch + Chinese Alert + shared section. Zero new deps. Never persist; never `BranchSelector`; never mock hot path.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Near-miss ranking / K budget | API / Backend (`NearMissDiagnostics`) | — | Already SoT; reuse analyze (D-07) |
| Snapshot → MatchRequest reconstruction | API / Backend (new thin service) | — | Multipart summary parse must stay server-side (D-05/D-08) |
| Honesty flags / Chinese warnings | API / Backend (+ FE Alert) | Browser Alert render | LOGN-03; Phase 20 tone |
| Shared NearMissSection | Browser / Client | — | LOGN-01 / Pitfall 7 |
| CallLogs expand trigger | Browser / Client | Admin diagnose GET | Lazy on expand (D-04) |
| Historical winner attribution | Existing log row | — | Unchanged; diagnose excludes winnerBranchId only for ranking |
| Live match selection | Mock plane / `BranchSelector` | — | **Do not touch** (D-06 / Pitfall 4) |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| React 19 + Ant Design 6 | project UI | Shared List + Chinese Alert | Existing TryMatchPanel / Phase 20 seed Alert [VERIFIED] |
| TypeScript / Vitest + RTL | project UI | Shared section + CallLogs expand tests | automated-testing.mdc + D-13 |
| Spring Boot 4.1 / JDK 21 | project BE | Admin logs controller + thin diagnose service | No new framework surface |
| Jackson 3 | BOM | Parse multipart summary JSON from `requestBodyText` | Same mapper style as capture [VERIFIED: `RequestSnapshotCapture`] |
| Existing `NearMissDiagnostics` | Phase 21 | Rank runner-ups | Never fork ranking |
| JUnit Jupiter 6 + AssertJ | test | Diagnose-from-log + no-persist + no-selector | Mirror `TryMatchServiceTest` near-miss cases |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `mock.try-match.near-miss-limit` (yml, default 5) | existing | Shared K budget | Inject into log diagnose service (D-07) [VERIFIED: `TryMatchService` `@Value`] |
| Phase 20 `seedCompleteness` / `warnings[]` | existing | Honesty precedent | Reuse or thin-extend on diagnose DTO (D-12) |
| `RequestSnapshotCapture` multipart summary shape | Phase 23 | Reconstruct parts | Inverse of capture (D-08) |

### Alternatives Considered (locked out — do not reopen)

| Instead of | Could Use | Why not |
|------------|-----------|---------|
| Admin diagnose-from-log | Client builds try-match sample + POST evaluate | CONTEXT D-05 prefers server recompute; avoids FE inventing ranking / multipart MIME lies |
| Persist nearMiss JSON on `request_log` | Instant expand without recompute | LOGN-F01 rejected; schema bloat + stale ranking [CITED: REQUIREMENTS / FEATURES] |
| Duplicate NearMiss List in CallLogs | Shared extract | Pitfall 7 / LOGN-01 |
| New distance / ranking library | Extend `NearMissDiagnostics` | STACK + D-07; zero deps |
| Feed near-miss into `BranchSelector` / mock 404 | “Smarter” winners | Pitfall 4 / NEAR-F01 / D-06 |

**Installation:** none — D-13 / STACK zero new deps.

**Version verification:** Near-miss DTO, K=5 yml, multipart summary, CallLogs expand already on JDK 21 / Boot 4.1 / React 19 tree. [VERIFIED]

## Package Legitimacy Audit

> Phase installs **no** external packages (D-13).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | — | N/A — no installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
CallLogsPage expand
     |
     +-- getLog(id)                 (existing snapshot detail)
     |
     +-- GET /api/logs/{id}/near-miss   (NEW — lazy diagnose)
              |
              v
     RequestLog (+ snapshot columns)
              |
              +-- reconstruct MatchRequest
              |     method/path from row
              |     query/headers from snapshot (or empty)
              |     body: string BodySnapshot OR multipart summary → MultipartPartView
              |
              +-- load CURRENT RoutingTable for endpointId
              |     (config-drift caveat documented)
              |
              +-- NearMissDiagnostics.analyze(..., winnerBranchId=log.branchId, limit=K)
              |     NEVER BranchSelector.select
              |
              v
     { nearMisses[], warnings[] / honesty flags }
              |
              v
     Chinese Alert (if incomplete) + shared NearMissSection
              |
              testid wrapper: log-near-misses → NearMissSection (shared markup)

TryMatchPanel (unchanged behavior)
     POST evaluate → TryMatchService → NearMissDiagnostics
     imports shared NearMissSection (testid try-match-near-misses)
```

### Recommended Project Structure (touch list overview)

```
mock-board-ui/src/
├── components/NearMissSection.tsx          # NEW extract (+ optional .test.tsx)
├── components/TryMatchPanel.tsx            # MOD — import shared section
├── components/TryMatchPanel.test.tsx       # MOD — keep smoke; move isomorphic cases
├── components/CallLogsPage.tsx             # MOD — expand diagnose + Alert + section
├── components/CallLogsPage.test.tsx        # MOD — expand → near-miss + honesty
└── api/logs.ts                             # MOD — getLogNearMiss / response types

src/main/java/com/mockboard/admin/
├── RequestLogController.java               # MOD — GET /{id}/near-miss
├── RequestLogNearMissService.java          # NEW thin — reconstruct + analyze
├── dto/LogNearMissResponse.java            # NEW — nearMisses + honesty warnings
└── (optional) SnapshotBodyReconstructor    # NEW pure helper — multipart summary parse

src/test/java/com/mockboard/admin/
├── RequestLogNearMissServiceTest.java      # NEW — recompute, multipart, honesty, no persist
└── (optional) RequestLogNearMissApiTest    # NEW — HTTP contract

Do NOT MOD: BranchSelector, MockDispatchFilter, RequestLog entity schema, Flyway, NearMissDiagnostics ranking formula
```

### Pattern 1: Shared NearMissSection extract (LOGN-01)

**What:** Lift private `NearMissSection` + `failedBodyLine` helpers from `TryMatchPanel` into a shared module. Props: `nearMisses: NearMissCandidate[]` plus optional `testId` (default `try-match-near-misses`) so CallLogs can pass `log-near-misses` on a wrapper **or** as the root testid. Preserve Chinese title「接近命中的分支」, hide `distance`, render server `failedQuery` / `failedHeader` / `failedBody` summaries only. [CITED: D-01/D-02] [VERIFIED: `TryMatchPanel.tsx` L285–353]

**Vitest:** Move list-render cases to `NearMissSection.test.tsx`; TryMatchPanel keeps “evaluate returns nearMisses → section present” smoke; CallLogs asserts expand path. [CITED: D-03]

### Pattern 2: Admin diagnose-from-log recompute (LOGN-02)

**What:** New admin endpoint under `RequestLogController`:

```text
GET /api/logs/{id}/near-miss
```

Preferred over POST (read-only recompute; id is enough). [ASSUMED] GET is thinner and matches expand UX; POST only if planner needs body options later.

**Service steps:**

1. `RequestLogRepository.findById` — 404 if missing.
2. Build `MatchRequest`:
   - `method` / `normalizedPath` from row (always).
   - `query` / `headers` from snapshot columns when `requestSnapshotPresent`; else empty maps.
   - Body via Pattern 3 reconstruction.
3. Resolve **current** endpoint table for `endpointId` (same spirit as `TryMatchService.endpointTable` / `RouteRegistry`). If `endpointId` null → empty `nearMisses` + honesty (method/path-only diagnose meaningless without scoped branches) — document in PLAN. [ASSUMED]
4. `winnerBranchId` = historical `log.branchId` (may be null on miss) — excludes that id from candidates if still present; does **not** re-run `BranchSelector`.
5. `NearMissDiagnostics.analyze(endpoints, matchRequest, winnerBranchId, om, nearMissLimit, configForNames)`.
6. Return DTO; **no repository save**; assert entity has no near-miss columns. [VERIFIED: `RequestLog.java` snapshot columns only]

**K budget:** Inject `@Value("${mock.try-match.near-miss-limit:5}")` — same key as try-match (D-07). [VERIFIED]

**Update sole-call-site javadoc** on `TryMatchService.diagnoseNearMisses` — Phase 25 adds a second admin call site by design.

### Pattern 3: Snapshot → BodySnapshot reconstruction (D-08/D-09)

**What:** Pure helper (recommended) that mirrors inverse of `RequestSnapshotCapture.buildMultipartSummary`:

| Snapshot state | BodySnapshot build |
|----------------|-------------------|
| Absent / no body text | `null` or empty string snapshot — body diagnose empty; Q/H still run |
| Non-multipart text | 3-arg `BodySnapshot(raw?, text, contentType)` like try-match string path |
| JSON with `"kind":"multipart"` | 6-arg parts snapshot: `decodedText=null`, map `parts[]` → `MultipartPartView(name, file, filename→submittedFilename, text→textValue, valueTruncated)` |
| Multipart + `overflow:true` / file parts / `valueTruncated` | Set honesty multipart-opaque (and usually truncated already on entity) |

**Critical:** Never pass multipart summary JSON string into string-body CONTAINS / JSON_ASSERT path. Detect `kind=multipart` **before** treating as text. [CITED: PITFALLS; Phase 23 D-17] [VERIFIED: summary shape L123–129]

**File parts:** Persist without `text` — reconstruct `file=true`, `textValue=null`. EQUALS/CONTAINS on text cannot succeed; PRESENT / FILENAME_EQUALS still meaningful. Honesty Alert must say body diagnose may be incomplete. [CITED: D-10; Discretion on aggression]

**Truncated multipart JSON** (UTF-8 cut mid-summary): parse failure → treat as multipart-opaque + body unavailable; still return Q/H near-miss if headers/query present. [ASSUMED]

### Pattern 4: Honesty Alert on CallLogs expand (LOGN-03)

**What:** Mirror Phase 20 seed-warning tone (`Alert` + Chinese copy + `data-testid`). Show when diagnose reports incomplete diagnosis:

| Condition | Suggested honesty signal | UI |
|-----------|--------------------------|----|
| Snapshot absent / METHOD_PATH_ONLY | `warnings[]` or flag `absent` | Alert: 无请求快照 / 仅方法与路径 — 接近命中仅为最佳努力 |
| Truncated / BODY_PARTIAL | `truncated` | Alert: Body 已截断 — 勿视为完整诊断 |
| Multipart opaque / overflow / file-only | `multipartOpaque` | Alert: multipart 快照为摘要 — Body 字段诊断可能不完整 |

Wire options (D-12 — pick thinner in PLAN):

- **A (recommended):** Diagnose response `{ nearMisses, warnings: string[] }` — server builds Chinese strings (React only renders). Reuses Phase 20 “server owns copy” pattern from `RequestLogResponse.warningsFor`.
- **B:** `{ nearMisses, nearMissHonesty: { absent, truncated, multipartOpaque } }` — FE maps to Chinese (more FE churn).

Empty `nearMisses` + Alert alone is valid (D-11). Do not hide Alert when list is non-empty if honesty flags set — list is best-effort, not full diagnosis.

### Anti-Patterns to Avoid

- Duplicating NearMiss List markup in `CallLogsPage` (Pitfall 7).
- Persisting near-miss JSON / Flyway columns (LOGN-F01 / D-04).
- Calling `BranchSelector` or importing `NearMissDiagnostics` into `MockDispatchFilter` (Pitfall 4).
- Client-side ranking or inventing failedRule strings in React (D-05).
- Treating multipart summary JSON as whole-body CONTAINS text (D-08 / PITFALLS).
- Silent empty panel when snapshot off (Pitfall 5).
- Implying Alert + list means complete body diagnosis (D-11).
- New ranking libraries / npm deps (D-13).
- Changing historical winner fields on the log row.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Near-miss ranking | New scorer / WireMock distance | `NearMissDiagnostics.analyze` | D-07; Phase 21 SoT |
| Winner selection on expand | Re-run `BranchSelector` | Historical `branchId` on log only | D-06 |
| Multipart MIME parse from snapshot | mime4j / boundary scanner | Parse summary JSON → `MultipartPartView` | Phase 23 D-17; zero deps |
| Persist diagnostics | Flyway + JSON column | Lazy GET recompute | LOGN-02 / FEATURES anti-feature |
| Divergent UI | Second List in CallLogs | Shared `NearMissSection` | LOGN-01 / Pitfall 7 |
| Honesty copy invention ad-hoc in JSX only | Hardcoded without cases | Server `warnings[]` or typed honesty + Vitest matrix | LOGN-03 / Phase 20 |

**Key insight:** Phase 25 is mostly **plumbing + honesty** — ranking and panel chrome already exist. Risk is reconstruction (multipart summary) and keeping BranchSelector / persistence frozen.

## Common Pitfalls

### Pitfall 1: Divergent NearMiss UI (Pitfall 7)
**What goes wrong:** CallLogs copies List markup; later panel fix drifts.  
**Why:** Extract feels “extra” after API work.  
**How to avoid:** Extract shared component in wave 0/1 before CallLogs wiring; shared Vitest owns isomorphic cases. [CITED: `25-CONTEXT.md` specifics; research PITFALLS]  
**Warning signs:** Two 「接近命中的分支」 implementations.

### Pitfall 2: Selector / hot-path creep (Pitfall 4)
**What goes wrong:** Diagnose “helpfully” picks a new winner or imports diagnostics into dispatch.  
**Why:** WireMock blurs diagnose vs select.  
**How to avoid:** Service only calls `NearMissDiagnostics.analyze`; tests assert no `BranchSelector` interaction and mock filter unchanged; code review gate. [CITED: D-06]  
**Warning signs:** Imports of `NearMissDiagnostics` from `MockDispatchFilter` / `BranchSelector`.

### Pitfall 3: Honesty gap when snapshot off (Pitfall 5)
**What goes wrong:** Expand shows empty near-miss with no Alert → operators think “rules are fine.”  
**Why:** Default `mock.logs.snapshot-enabled=false`. [CITED: Phase 20 D-01]  
**How to avoid:** Always fetch diagnose on expand; Alert when absent/truncated/multipart-opaque even if `nearMisses=[]`.  
**Warning signs:** Vitest only covers happy snapshot path.

### Pitfall 4: Multipart summary treated as text body
**What goes wrong:** `requestBodyText` starts with `{"kind":"multipart"...}` fed to JSON_ASSERT / CONTAINS → nonsense failures or false near-miss.  
**Why:** Same column stores text and summary JSON. [VERIFIED: `RequestSnapshotCapture`]  
**How to avoid:** Detect `kind=multipart` first; reconstruct parts; never string-match boundary/summary.  
**Warning signs:** failedBody summaries quoting raw JSON keys `kind`/`overflow`.

### Pitfall 5: Config drift misunderstood as bug
**What goes wrong:** Operators expect near-miss “as of request time”; current rules differ → confusion.  
**Why:** No historical config versioning (deferred). [CITED: CONTEXT deferred]  
**How to avoid:** Document in PLAN / optional secondary Alert or help text: runner-ups reflect **current** config; log row winner is historical.  
**Warning signs:** Support tickets “near-miss disagrees with attribution.”

### Pitfall 6: Eager compute / persist temptation
**What goes wrong:** Compute on list load or write JSON at capture time “for speed.”  
**Why:** Expand latency anxiety.  
**How to avoid:** Lazy GET only; retention already deletes snapshots with rows; K=5 keeps CPU bounded. [CITED: D-04]  
**Warning signs:** Flyway PR or list endpoint returning `nearMisses`.

## Code Examples

### Shared section contract (extract)

```tsx
// NearMissSection.tsx — presentation only; hide distance
export function NearMissSection({
  nearMisses,
  'data-testid': testId = 'try-match-near-misses',
}: {
  nearMisses: NearMissCandidate[]
  'data-testid'?: string
}) {
  if (nearMisses.length === 0) return null
  return (
    <div data-testid={testId} style={{ marginTop: 16 }}>
      <Typography.Text strong>接近命中的分支</Typography.Text>
      {/* List: branchName|#branchListIndex + failedQuery/Header/Body */}
    </div>
  )
}
```

[VERIFIED: current inline implementation L285–353]

### Multipart summary → parts (inverse of capture)

```java
// Sketch — detect kind before string BodySnapshot
JsonNode root = objectMapper.readTree(bodyText);
if ("multipart".equals(textOrNull(root, "kind"))) {
    boolean overflow = root.path("overflow").asBoolean(false);
    List<MultipartPartView> views = new ArrayList<>();
    for (JsonNode p : root.path("parts")) {
        boolean file = p.path("file").asBoolean(false);
        views.add(new MultipartPartView(
            p.path("name").asText(null),
            file,
            textOrNull(p, "filename"),
            file ? null : textOrNull(p, "text"),  // never invent file bytes
            p.path("valueTruncated").asBoolean(false)));
    }
    return new BodySnapshot(null, null, contentType, views, overflow,
            textOrNull(root, "overflowReason"));
}
```

[VERIFIED: capture shape L98–132; `MultipartPartView` L70–75]

### Diagnose response (recommended thin wire)

```json
{
  "nearMisses": [
    {
      "endpointId": "...",
      "branchId": "almost",
      "branchName": "接近",
      "branchListIndex": 1,
      "distance": 1.0,
      "failedQuery": ["token EQUALS"],
      "failedHeader": [],
      "failedBody": [{ "summary": "…", "type": "MULTIPART_FIELDS" }]
    }
  ],
  "warnings": [
    "该调用未保存完整请求快照（快照默认关闭或缺失）。接近命中仅基于方法/路径等可用维度，不能视为完整 Body 诊断。"
  ]
}
```

Same `NearMissCandidate` records as try-match. [VERIFIED: `NearMissCandidate.java`; `tryMatch.ts` L50–58]

### CallLogs expand trigger

```tsx
// Inside LogExpandPanel — parallel or after getLog
useEffect(() => {
  let cancelled = false
  void getLogNearMiss(record.id).then((res) => {
    if (!cancelled) {
      setNearMisses(res.nearMisses ?? [])
      setNearMissWarnings(res.warnings ?? [])
    }
  })
  return () => { cancelled = true }
}, [record.id])
```

[ASSUMED] refetch every expand (no cache) is simplest honesty; cache per id is discretion.

## File Touch List

| File | Action | Requirement |
|------|--------|-------------|
| `mock-board-ui/src/components/NearMissSection.tsx` | NEW | LOGN-01 extract |
| `mock-board-ui/src/components/NearMissSection.test.tsx` | NEW | D-13 shared Vitest |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | MOD | Import shared; keep evaluate smoke |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | MOD | Slim isomorphic cases → shared; keep smoke |
| `mock-board-ui/src/components/CallLogsPage.tsx` | MOD | LOGN-01/02/03 expand wiring |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | MOD | Expand → section + honesty Alert |
| `mock-board-ui/src/api/logs.ts` | MOD | `getLogNearMiss` + types |
| `src/main/java/.../RequestLogController.java` | MOD | `GET /{id}/near-miss` |
| `src/main/java/.../RequestLogNearMissService.java` | NEW | Reconstruct + analyze |
| `src/main/java/.../dto/LogNearMissResponse.java` | NEW | `nearMisses` + `warnings` |
| `src/main/java/.../SnapshotBodyReconstructor.java` (or package-private helper) | NEW | Multipart summary parse |
| `src/test/java/.../RequestLogNearMissServiceTest.java` | NEW | D-13 backend proofs |
| `src/test/java/.../TryMatchServiceTest.java` | KEEP/smoke | Regression near-miss still green |
| `src/main/java/.../TryMatchService.java` | MOD javadoc only | Second call site note |

**Do not touch (out of scope):** `BranchSelector`, `MockDispatchFilter`, `RequestLog` entity / Flyway migrations, `NearMissDiagnostics` ranking formula (unless tiny shared constant extract), Matching Studio, try-match multipart authoring, NEAR-F01 404 bodies.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Panel-only near-miss | Panel + CallLogs isomorphic via shared section | Phase 25 | LOGN-01 |
| No log diagnose API | Lazy diagnose-from-log recompute | Phase 25 | LOGN-02 |
| Snapshot seed honesty only on Try Match | Expand honesty Alert for log near-miss | Phase 25 | LOGN-03 |
| Multipart snapshot summary | Reconstruct to `MultipartPartView` | Phase 23 capture → 25 consume | Body-aware log diagnose |

**Deprecated/outdated:**

- “Near-miss never on CallLogs” (Phase 21 D-09) — superseded by LOGN-* for v2.4.
- Phase 24 D-12 “do not extract NearMissSection” — that deferral is this phase.
- Client evaluate-as-diagnose as primary path — CONTEXT locks server diagnose-from-log.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `GET /api/logs/{id}/near-miss` is better than POST for lazy expand | Pattern 2 / Discretion | Rename only; behavior same |
| A2 | Server-owned Chinese `warnings[]` is thinner than FE honesty enum map | Pattern 4 / D-12 | Either satisfies LOGN-03 if Alert covers three cases |
| A3 | Null `endpointId` on log → empty nearMisses + honesty (no global table scan) | Pattern 2 | May want global_fallback path later — out of MVP |
| A4 | Historical `branchId` as `winnerBranchId` is correct even if branch deleted from current config | Pattern 2 | Deleted id simply won’t match exclusion; candidates still rank |
| A5 | Truncated multipart JSON parse failure → opaque + no body views | Pattern 3 | May over-warn; safer than false confidence |
| A6 | Refetch diagnose every expand (no cache) is acceptable | Discretion | Cache reduces load; risk stale after config edit while row stays expanded |
| A7 | Restoring shared section under `components/` (not `matching/`) matches existing TryMatch imports | Discretion | Path bikeshed only |

## Open Questions

1. **GET vs POST diagnose route?**
   - What we know: CONTEXT prefers admin diagnose-from-log; exact verb is discretion. [CITED: D-05 / Discretion]
   - **RESOLVED (research recommendation):** **`GET /api/logs/{id}/near-miss`** — read-only, expand-friendly.

2. **Honesty wire: `warnings[]` vs `nearMissHonesty` flags?**
   - What we know: D-12 allows either; Phase 20 already uses `warnings[]` on log DTO. [VERIFIED: `RequestLogResponse`]
   - **RESOLVED (research recommendation):** Prefer **`warnings[]` on diagnose response** (server Chinese). Optionally add boolean flags later if FE needs branching without string match.

3. **Should CallLogs reuse `getLog` detail then client-call try-match evaluate?**
   - **RESOLVED:** No — CONTEXT locks diagnose-from-log + server `NearMissDiagnostics` (D-05). Avoid FE multipart reconstruction.

4. **Config-drift UX depth?**
   - What we know: Document caveat; historical versioning deferred. [CITED: CONTEXT]
   - **OPEN (planner):** Optional one-line secondary note under Alert vs docs-only. Not blocking LOGN-03.

5. **File-part aggression: PRESENT-only vs also FILENAME_EQUALS from summary `filename`?**
   - What we know: Capture stores `filename` for file parts; omits `text`. [VERIFIED: L102–107]
   - **RESOLVED:** Reconstruct `submittedFilename` from `filename` so FILENAME_EQUALS diagnose works; text ops remain incomplete → multipart-opaque honesty when any `file:true` part exists **or** overflow.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Maven test | ✓ (project) | 21 | Explicit JAVA_HOME if PATH is older JDK |
| Maven 3.9+ | Backend tests | ✓ | 3.9.x | — |
| Node 20.19+ / 22.12+ | Vitest UI | ✓ (Vite 8 project) | — | — |
| New ranking / MIME libs | — | N/A | — | **Do not add** |

**Missing dependencies with no fallback:** none for planning.

## Validation Architecture

> `workflow.nyquist_validation` is enabled in `.planning/config.json`. [VERIFIED: config.json — assume same as Phase 24]

### Test Framework

| Property | Value |
|----------|-------|
| Frontend | Vitest + RTL (`mock-board-ui`) |
| Backend | JUnit Jupiter 6 + AssertJ (`spring-boot-starter-test`) |
| Quick FE | `npm test -- NearMissSection CallLogsPage TryMatchPanel` (cwd `mock-board-ui`) |
| Quick BE | `mvn -q -Dtest=RequestLogNearMissServiceTest,TryMatchServiceTest,NearMissDiagnosticsTest test` |
| Full gate | `mvn -q verify` + UI test script used by CI |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| LOGN-01 | Shared section renders title + branch + failed dims; hides distance | Vitest | NearMissSection.test | ❌ NEW |
| LOGN-01 | TryMatchPanel still shows section after extract | Vitest | TryMatchPanel.test smoke | ✅ extend |
| LOGN-01/02 | CallLogs expand fetches diagnose + mounts section (`log-near-misses`) | Vitest/RTL | CallLogsPage.test | ✅ extend |
| LOGN-02 | Diagnose returns nearMisses; no DB write / no near-miss columns | unit/IT | RequestLogNearMissServiceTest | ❌ NEW |
| LOGN-02 | Service does not call BranchSelector for winner | unit (mock/verify) | RequestLogNearMissServiceTest | ❌ NEW |
| LOGN-02 | Multipart summary → parts; not string CONTAINS on JSON | unit | SnapshotBodyReconstructor / service test | ❌ NEW |
| LOGN-03 | Alert when absent / truncated / multipart-opaque | Vitest | CallLogsPage.test | ✅ extend |
| D-13 | Try-match evaluate near-miss regression | unit | TryMatchServiceTest | ✅ keep green |

### Sampling Rate

- **Per task:** targeted Vitest / surefire for touched seam
- **Per wave:** FE NearMissSection + CallLogsPage; BE near-miss service + TryMatch regression
- **Phase gate:** FE green + `mvn verify`; ROADMAP success criteria 1–3

### Wave 0 Gaps

- [ ] Extract `NearMissSection` module + shared Vitest
- [ ] `LogNearMissResponse` + controller mapping
- [ ] Snapshot → `BodySnapshot` reconstructor (multipart `kind`)
- [ ] CallLogs expand diagnose fetch + Alert testids
- [ ] Backend proofs: no persist, no BranchSelector winner
- [ ] Framework install: **none**

## Security Domain

> `security_enforcement` enabled; ASVS level 1. [CITED: Phase 24 RESEARCH / config]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V4 Access Control | yes | Diagnose stays **admin** plane (`/api/logs`); never mock-plane 404 bodies (NEAR-F01) |
| V5 Input Validation | yes | Log id UUID path; reconstruct caps already in stored snapshot; K budget bounds CPU |
| V7 Error Handling | yes | 404 missing log; Chinese warnings; no stack leak |
| V9 Communications | partial | Detail/diagnose already return redacted headers as stored — do not un-redact |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Config leak via near-miss on public mock 404 | Information Disclosure | Admin-only diagnose; NEAR-F01 out of scope |
| Expand DoS via huge ranking | Denial of Service | K=`near-miss-limit`; snapshot already capped ~64KiB |
| Stale persisted ranking as authority | Tampering / Integrity | Never persist; recompute from current table + honesty |

## Project Constraints (from CLAUDE.md)

- **Tech stack:** JDK 21 + Spring Boot 4.x — user-mandated; Boot 4.x baseline JDK 17+, JDK 21 LTS.
- **Tech stack:** Custom mock engine inspired by WireMock/Mockoon — keep control of UI/DB/script evolution (do not embed WireMock near-miss into winner selection).
- **Storage:** H2 for v1 with storage abstraction — **no new near-miss columns**; recompute avoids schema lock-in.
- **Deployment:** Shared server + DB config — snapshot often off; honesty Alert is the product-correct default-off experience.
- **Scope:** v1 REST/HTTP only — log near-miss stays on HTTP call logs.
- **Core value:** Configure in UI → save → immediately callable — call-log near-miss helps operators debug why a live call missed without changing live winners.
- **Automated testing:** Mandatory for new features/UI behavior (Vitest + backend tests in same change). [CITED: `.cursor/rules/automated-testing.mdc`]

## Discretion Recommendations (for planner)

| Topic | Recommendation | Confidence |
|-------|----------------|------------|
| Route | `GET /api/logs/{id}/near-miss` | HIGH |
| Shared file path | `mock-board-ui/src/components/NearMissSection.tsx` | HIGH |
| Call-log testid | Wrapper/root `log-near-misses`; shared section accepts `data-testid` prop | HIGH |
| Honesty wire | Server `warnings: string[]` covering absent / truncated / multipart-opaque | HIGH |
| Cache | Refetch every expand (simplest); optional per-id memo later | MEDIUM |
| File parts | Reconstruct filename; always set multipart-opaque honesty if any file part or overflow | HIGH |
| Null endpointId | Empty nearMisses + absent/incomplete warning | HIGH |
| Config-drift copy | One short Chinese note in PLAN help or secondary Alert line | MEDIUM |
| Build order | (1) extract UI (2) reconstructor + API (3) CallLogs wire (4) honesty matrix tests | HIGH |

## Prior Phase Pattern (Phase 20 / 21)

Reuse:

- Phase 21: `NearMissCandidate` DTO, K=5, Chinese failed summaries, hide distance, never BranchSelector
- Phase 20: CallLogs expand `getLog` lazy fetch; seed-warning Alert tone; `seedCompleteness` / `warnings[]`
- Phase 23: multipart summary JSON in `bodyText` + `requestSnapshotTruncated` honesty signal
- Phase 24: NearMissSection extract deferred here; try-match parts path is reference for `MultipartPartView` construction

[CITED: `20-CONTEXT.md`, `21-CONTEXT.md`, `23-CONTEXT.md` D-17, `24-CONTEXT.md` D-12]

## Sources

### Primary (HIGH confidence)
- `.planning/phases/25-call-log-near-miss/25-CONTEXT.md` (D-01..D-13)
- `.planning/REQUIREMENTS.md` LOGN-01..03; `.planning/ROADMAP.md` Phase 25; `.planning/STATE.md`
- `.planning/research/{SUMMARY,ARCHITECTURE,FEATURES,PITFALLS,STACK}.md` (v2.4)
- `.planning/milestones/v2.3-phases/21-panel-near-miss/21-CONTEXT.md`
- `.planning/milestones/v2.3-phases/20-request-snapshot/20-CONTEXT.md`
- `.planning/phases/23-multipart-engine-model/23-CONTEXT.md` (D-17)
- `.planning/phases/24-matching-studio-try-match-multipart/24-CONTEXT.md` (D-12 deferral)
- Code: `TryMatchPanel.tsx` NearMissSection, `CallLogsPage.tsx` expand, `NearMissDiagnostics.java`, `TryMatchService.java`, `NearMissCandidate.java`, `RequestLogResponse.java`, `RequestSnapshotCapture.java`, `RequestLogController.java`, `RequestLog.java`, `tryMatch.ts`, `logs.ts`
- `CLAUDE.md` Project Constraints; `.cursor/rules/automated-testing.mdc`

### Secondary (MEDIUM confidence)
- Exact Chinese Alert microcopy (must cover three honesty cases)
- Whether truncated multipart JSON partial-parse is worth attempting vs opaque-only
- Optional config-drift secondary note UX depth

### Tertiary (LOW confidence)
- Playwright journey expand→near-miss (ROADMAP UI hint: yes — Vitest covers interactive behavior; Playwright optional)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new deps; reuse Phase 20/21 patterns
- Architecture: HIGH — diagnose-from-log + shared section seams clear
- Pitfalls: HIGH — selector creep, honesty gap, multipart summary verified
- Honesty wire / Chinese copy: MEDIUM — locked intent; exact strings discretionary

**Research date:** 2026-08-12  
**Valid until:** 2026-09-11 (30 days — re-check if try-match near-miss DTO or snapshot summary shape changes)

---

## RESEARCH COMPLETE

Phase 25 research is ready for `/gsd-plan-phase 25`. No PLAN.md created; no code implemented.
