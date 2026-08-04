# Phase 20: Request Snapshot - Research

**Researched:** 2026-08-04
**Domain:** Opt-in truncated request capture on mock-plane call logs + Try Match seed completeness
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
### Capture enablement (SNAP-04) — yml-only global opt-in
- **D-01:** Master switch **`mock.logs.snapshot-enabled`** defaults to **`false`**. With default off, enqueue/persist leaves snapshot columns null/absent and **no request bodies** are stored (preserves Phase 7 storage contract until ops enable).
- **D-02:** Body persist ceiling **`mock.logs.snapshot-body-max-bytes`** defaults to **`65536`** (~64 KiB), independent of matching’s request-body buffer. Cap is enforced **at persist/write time**, never “store full then truncate in UI only.”
- **D-03:** Phase 20 config surface is **application.yml / env only** (same MVP pattern as Phase 7 retention/queue knobs — no admin Settings UI, no per-endpoint `storeRequestSnapshot`). Solo/LAN deploys flip the flag via profile/env; product default stays off for shared servers.
- **D-04:** Intentionally revise `RequestLog` javadoc / Phase 7 D-02–D-05 “never store body / no redaction” for the **opt-in snapshot path only**. Size/attribution fields remain; response bodies and response headers stay unstored.

### Persist shape & capture point (SNAP-01)
- **D-05:** Additive Flyway migration (next version after V4 — e.g. `V5__request_log_snapshot.sql`): nullable query JSON, headers JSON, body text, plus `request_snapshot_present` and `request_snapshot_truncated` booleans (NOT NULL default false). Follow existing H2 `MODE=PostgreSQL` / JSONB patterns from V3.
- **D-06:** Capture only in **`MockDispatchFilter.finalizeLog`** from the already-buffered **`MatchRequest`** (query / headers / `BodySnapshot`). Do **not** re-read the servlet input stream. Extend **`CallLogEvent`** → writer → entity; when disabled, leave snapshot fields empty.
- **D-07:** Keep existing **`requestBodyTruncated`** semantics for **match-time** body buffer truncation. Use separate **`requestSnapshotTruncated`** when the **stored** snapshot body was cut by the persist ceiling. Do not overload one flag for both meanings.
- **D-08:** Request-only snapshot — **no response body** storage. Response size/content-type metadata unchanged.

### Header redaction (SNAP-02)
- **D-09:** At persist/enqueue time, redact sensitive headers before they hit the queue/DB. Minimum denylist (case-insensitive names): **`Authorization`**, **`Proxy-Authorization`**, **`Cookie`**, **`Set-Cookie`**. Replace values with a fixed sentinel (e.g. `[REDACTED]`), do not store cleartext.
- **D-10:** **No body field-level redaction** in v2.3 — document residual body PII/secret risk in operator-facing copy / deploy notes. Prefer opt-in + truncate over false security theater.

### Seed completeness & Try Match UX (SNAP-03)
- **D-11:** Server emits a structured **seed completeness** contract on log DTOs used for seeding: enum (or equivalent) **`METHOD_PATH_ONLY` | `QUERY_HEADERS` | `BODY_PARTIAL` | `BODY_FULL`**, plus optional `warnings[]`. When snapshot disabled / absent → `METHOD_PATH_ONLY` (Phase 18 behavior preserved).
- **D-12:** Upgrade **`TryMatchPanel`「从最近调用日志填充」**: when the selected log has a snapshot, prefill method, path, query, headers, and body; show Chinese Alert only when completeness is not `BODY_FULL` (e.g. truncated → warn replay may differ; absent → Phase 18 incomplete copy). **Never** leave the hardcoded “仅保存方法与路径” Alert lying after a full/partial snapshot seed.
- **D-13:** Prefer newest log for the endpoint (Phase 18), then load full snapshot payload for that row before filling the form.

### API exposure & Call Logs UI
- **D-14:** **`GET /api/logs` list** returns snapshot **metadata flags** (`requestSnapshotPresent`, `requestSnapshotTruncated`, `seedCompleteness`) but **omits** query/headers/body text by default (bulk secret exfil / payload size). Add **`GET /api/logs/{id}`** detail that returns the full snapshot when present (redacted headers as stored).
- **D-15:** Call Logs expanded row: when `requestSnapshotPresent`, show truncation Tag/metadata and allow viewing redacted snapshot fields (fetch detail on expand). Primary one-click seed CTA remains Try Match panel; optional “用此日志填充试匹配” on log detail is Claude’s discretion if cheap — not required for SNAP-03.

### Testing & deps
- **D-16:** Automated coverage required: IT/MockMvc — default-off stores no body; enabled + oversize → truncated flag + capped length; Authorization/Cookie not persisted plaintext; seed/detail returns completeness warnings. Frontend Vitest — seed with snapshot fills KV/body and Alert branches; flag-off path keeps incomplete Alert. Zero new Maven/npm dependencies.
- **D-17:** Retention/purge continues to delete snapshot columns with parent rows (existing FIFO retention); no new retention UI.

### Claude's Discretion
- Exact Chinese Alert strings per `seedCompleteness` level (must stay honest).
- Flyway column type details (`CLOB`/`TEXT`/`JSONB`) as long as H2+PostgreSQL Testcontainers path is green.
- Optional `mock.logs.snapshot-redact-headers` extra denylist property vs fixed four-name list only.
- Whether Call Logs adds a secondary “seed Try Match” control vs panel-only CTA.
- Exact ProblemDetail / 404 behavior for `GET /api/logs/{id}` when missing.

### Deferred Ideas (OUT OF SCOPE)
- Per-endpoint `storeRequestSnapshot` toggle / admin Settings UI for snapshot knobs
- Body JSON key denylist / field-level PII redaction
- Response body journaling
- Panel near-miss diagnostics (Phase 21)
- Confirmed live send (Phase 22)
- MATCH-F08-LOG near-miss in call-log detail
- Always-on near-miss in mock 404 bodies (NEAR-F01)

None — discussion stayed within phase scope (extras captured as deferred above)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| SNAP-01 | Optional capture stores method/path/query/headers/body with ~64 KiB body cap + truncation metadata visible | Flyway V5 additive columns; capture in `finalizeLog` from `MatchRequest`; separate `requestSnapshotTruncated`; Call Logs + DTO flags |
| SNAP-02 | Sensitive headers redacted at persist (at least Authorization, Cookie) | Write-time denylist before queue/DB; Mockoon-aligned four-name minimum; ITs assert no plaintext |
| SNAP-03 | One-click Try Match seed from snapshot with truncation/incomplete warnings | List→detail seed; `seedCompleteness` + `warnings[]`; `TryMatchPanel` Alert branches |
| SNAP-04 | Default off on shared deployments; no bodies persisted when off | `mock.logs.snapshot-enabled=false` in yml; disabled path leaves snapshot null/absent |
</phase_requirements>

## Summary

Phase 20 extends the shipped call-log pipeline so operators can **opt in** to persist a capped, header-redacted copy of the mock-plane request on `request_log`, then one-click seed Try Match with honest completeness warnings. The product default stays **off** (SNAP-04); ARCHITECTURE’s “default on for LAN” is a **deploy profile choice**, not the shipped default [CITED: .planning/research/SUMMARY.md].

Implementation is **zero new dependencies**: Flyway `V5__request_log_snapshot.sql`, extend `CallLogEvent` → `RequestLogWriter` → entity/DTOs, capture only inside `MockDispatchFilter.finalizeLog` from in-memory `MatchRequest`, add `GET /api/logs/{id}`, and upgrade `TryMatchPanel` / `CallLogsPage` / `logs.ts` [VERIFIED: codebase + CONTEXT D-05..D-16].

**Primary recommendation:** Plan three waves — (1) schema + capture/redaction/writer + default-off ITs, (2) list metadata + detail API + seedCompleteness, (3) TryMatchPanel list→detail seed + Call Logs expand detail — keep redaction and cap on the write path, never on the UI alone.

## Project Constraints (from .cursor/rules/)

| Directive | Implication for Phase 20 |
|-----------|--------------------------|
| All new features/UI behavior need automated tests in the same change | SNAP-01..04 must ship with JUnit/`*IT` + Vitest RTL for seed/Alert/list-detail UX [VERIFIED: .cursor/rules/automated-testing.mdc] |
| Backend: `*Test.java` + failsafe `*IT.java` | Extend `RequestLogIT` / writer tests; add snapshot-enabled DynamicPropertySource cases |
| Frontend: Vitest + RTL for components; Playwright for journeys | Vitest required for `TryMatchPanel` / `CallLogsPage`; Playwright optional for this phase unless planner adds E2E wave |
| Pure visual style not required | 「已截断」 Tag copy is behavior/metadata, still covered by RTL assertions on presence |
| Do not mark complete without passing tests; bugs need regression tests | Phase gate = surefire + failsafe + `vitest run` green |

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Opt-in snapshot capture + body cap | API / Backend (mock plane) | Database / Storage | Capture only in `finalizeLog`; persist ceiling at write [VERIFIED: MockDispatchFilter.java] |
| Header redaction | API / Backend | — | Must happen before queue/DB so UI cannot leak cleartext [CITED: PITFALLS Pitfall 5] |
| Schema + retention of snapshot columns | Database / Storage | API / Backend | Flyway V5; existing FIFO `deleteOldest` deletes whole rows [VERIFIED: RequestLogWriter.java] |
| seedCompleteness / warnings contract | API / Backend | Browser / Client | Server owns honesty; panel only branches copy [CITED: CONTEXT D-11] |
| List omits bodies; detail returns snapshot | API / Backend | Browser / Client | Prevents bulk exfil [CITED: CONTEXT D-14] |
| Try Match one-click seed | Browser / Client | API / Backend | list newest → GET detail → fill form [CITED: CONTEXT D-12/D-13] |
| Call Logs truncation visibility | Browser / Client | API / Backend | Expand fetches detail when `requestSnapshotPresent` [CITED: CONTEXT D-15] |
| Enablement knobs | API / Backend (yml/env) | — | No Settings UI this phase [CITED: CONTEXT D-03] |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK 21 + Spring Boot 4.x (BOM) | project-locked | MVC filter, JPA, RestClient IT harness | Existing app; no stack change [VERIFIED: pom.xml `java.version=21`] |
| Flyway (`spring-boot-flyway`) | BOM-managed | `V5__request_log_snapshot.sql` | Proven JSONB + H2 `MODE=PostgreSQL` path [VERIFIED: application.yml + V3] |
| Hibernate `@JdbcTypeCode(SqlTypes.JSON)` | via Boot | Persist query/headers maps as JSONB | Same as `attribution` column [VERIFIED: RequestLog.java] |
| JUnit Jupiter + Spring Boot Test / failsafe `*IT` | via `spring-boot-starter-test` | Default-off / truncate / redaction ITs | Existing `RequestLogIT` pattern [VERIFIED: src/test/.../RequestLogIT.java] |
| React 19 + Ant Design + Vitest + RTL | UI lock | Seed Alert + Call Logs Tag/expand | Extend `TryMatchPanel` / `CallLogsPage` [VERIFIED: package.json + vitest.config.ts] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Existing `mock.logs.*` `@Value` wiring | N/A | Add `snapshot-enabled`, `snapshot-body-max-bytes` (+ optional redact list) | Mirror retention/queue knobs in `MockDispatchFilterConfig` [VERIFIED: MockDispatchFilterConfig.java] |
| `GlobalExceptionHandler` + `EntityNotFoundException` | N/A | `GET /api/logs/{id}` → 404 ProblemDetail | Same as `MockEndpointController` [VERIFIED: GlobalExceptionHandler.java] |
| Plain `fetch` in `logs.ts` | N/A | `getLog(id)` for seed/detail | Do not add TanStack Query [CITED: STACK.md] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| In-app snapshot columns | External HAR / MinIO | Overkill; retention already on `request_log` [CITED: STACK.md] |
| Always-on full body (Mockoon desktop) | Opt-in + 64 KiB | Shared-server PII/DB growth risk [CITED: mockoon.com docs] |
| New redaction library | First-party denylist map copy | Zero-deps lock; four names are trivial [CITED: CONTEXT D-16] |

**Installation:** none — **zero new Maven/npm dependencies** [CITED: CONTEXT D-16].

**Version verification:** No new packages. Existing toolchain: Maven 3.9.3 available; Node v24.5.0 available; default `java` on PATH is **8** — builds must use JDK **21** via Maven toolchains (`pom.xml` toolchain plugin) [VERIFIED: shell + pom.xml].

## Package Legitimacy Audit

> Phase installs **no** external packages.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
Mock-plane HTTP request
    │
    ▼
RequestBodyReader.read → BodySnapshot (≤ match max, else null)
    │
    ▼
MatchRequest(method, path, query, headers↓case, body)
    │
    ▼
Routing / response write
    │
    ▼
MockDispatchFilter.finalizeLog
    │
    ├─ snapshot-enabled == false ──► CallLogEvent (no snapshot fields)
    │
    └─ snapshot-enabled == true
           │
           ├─ copy query map
           ├─ copy headers → redact Authorization/Proxy-Authorization/Cookie/Set-Cookie
           ├─ body text from BodySnapshot.decodedText (or absent if null)
           │     └─ if UTF-8 length > snapshot-body-max-bytes → truncate + requestSnapshotTruncated
           └─ requestSnapshotPresent = true when any snapshot payload stored
    │
    ▼
RequestLogWriter.enqueue (async bounded queue) → persist RequestLog (+ V5 columns)
    │
    ▼
Admin plane
    ├─ GET /api/logs          → metadata flags + seedCompleteness (no query/headers/body)
    └─ GET /api/logs/{id}     → full redacted snapshot when present
    │
    ▼
UI
    ├─ TryMatchPanel: listLogs → newest id → getLog(id) → fill form + Alert by completeness
    └─ CallLogsPage: expand → getLog(id) when present → show 「已截断」 / fields
```

### Recommended Project Structure

```text
src/main/resources/db/migration/
  V5__request_log_snapshot.sql          # NEW — additive columns
src/main/java/com/mockboard/
  dispatch/
    MockDispatchFilter.java             # MOD — snapshot into CallLogEvent
    MockDispatchFilterConfig.java       # MOD — snapshot @Value props
    RequestSnapshotCapture.java         # NEW (optional helper) — truncate + redact
  logging/
    CallLogEvent.java                   # MOD — snapshot payload fields
    RequestLogWriter.java               # MOD — map snapshot fields
    SeedCompleteness.java               # NEW — enum
  domain/RequestLog.java                # MOD — columns + javadoc (D-04)
  admin/
    RequestLogController.java           # MOD — GET /{id}
    RequestLogService.java              # MOD — detail + completeness mapping
    dto/RequestLogResponse.java         # MOD — list vs detail factories
mock-board-ui/src/
  api/logs.ts                           # MOD — flags + getLog
  components/TryMatchPanel.tsx          # MOD — seed fill + Alert branches
  components/CallLogsPage.tsx           # MOD — truncation + detail fetch
```

### Pattern 1: Additive Flyway snapshot columns

**What:** Nullable JSON/text + boolean flags on `request_log`.  
**When to use:** Always for SNAP-01 storage.  
**Example (opinionated, H2+PG portable):** [CITED: ARCHITECTURE.md Pattern 1]

```sql
-- V5__request_log_snapshot.sql
ALTER TABLE request_log ADD COLUMN request_query_json JSONB;
ALTER TABLE request_log ADD COLUMN request_headers_json JSONB;
ALTER TABLE request_log ADD COLUMN request_body_text CLOB;
ALTER TABLE request_log ADD COLUMN request_snapshot_truncated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE request_log ADD COLUMN request_snapshot_present BOOLEAN NOT NULL DEFAULT FALSE;
```

Entity mapping: `@JdbcTypeCode(SqlTypes.JSON)` for maps; `String`/`@Lob` or `columnDefinition` for body text — choose whatever keeps H2 mem IT + Testcontainers PG green (discretion) [ASSUMED: CLOB vs TEXT both OK under MODE=PostgreSQL if Hibernate validates].

### Pattern 2: Capture + redact before enqueue

**What:** Build snapshot payload in `finalizeLog` from `MatchRequest`; never re-read servlet stream.  
**When to use:** Every mock-plane log path that already calls `finalizeLog`.  
**Verified facts:**
- `MatchRequest` already carries `Map<String,List<String>> queryParams`, lowercase header keys, `BodySnapshot` [VERIFIED: MatchRequest.java, MockDispatchFilter.headers()]
- `BodySnapshot` is `null` when multipart or body exceeds **match** max (`mock.matching.request-body-max-bytes`, default 1 MiB) — then `requestBodyTruncated=true` and **no body bytes exist to snapshot** [VERIFIED: RequestBodyReader.java, requestMetrics()]
- Snapshot cap is independent (64 KiB) and only applies when decoded text is present [CITED: CONTEXT D-02/D-07]

**Redaction:** Case-insensitive name match against denylist; values → `[REDACTED]` (fixed sentinel). Headers map keys are already lowercased at capture — denylist compare with `Locale.ROOT` lowercasing [VERIFIED: headers()]. Mockoon also redacts `x-api-key` / `api-key` / `x-auth-token` in file/API logs; Phase 20 locks four names — optional extra property is discretion [CITED: mockoon.com/docs/latest/logging-and-recording/requests-logging/].

### Pattern 3: List metadata / detail payload split

**What:** List DTO includes flags + `seedCompleteness` (+ optional short `warnings[]`); omits query/headers/body. Detail DTO includes full snapshot fields as stored.  
**When to use:** Always (SNAP-03 + PITFALLS bulk-exfil).  
**seedCompleteness derivation (prescriptive):**

| Condition | seedCompleteness |
|-----------|------------------|
| `!requestSnapshotPresent` | `METHOD_PATH_ONLY` |
| Present, no body text (headers/query only, or match-buffer miss) | `QUERY_HEADERS` |
| Present, body stored but `requestSnapshotTruncated` | `BODY_PARTIAL` |
| Present, body stored, not snapshot-truncated | `BODY_FULL` |

Note: match-time `requestBodyTruncated` without stored body → treat as `QUERY_HEADERS` (or `METHOD_PATH_ONLY` if snapshot off) and warn that live body was unavailable for capture [ASSUMED: best UX mapping; confirm in plan if product wants a fifth enum — deferred extras not allowed, so fold into warnings].

### Pattern 4: Try Match seed = list then detail

**What:** Keep Phase 18 newest-by-endpoint list; then `GET /api/logs/{id}` before `form.setFieldsValue`.  
**When to use:** SNAP-03.  
**Map detail → form:** query map → `KvRow[]`; headers map → `KvRow[]` (values already redacted); body string → textarea. Try-match sample expects `Record<string,string[]>` query and `Record<string,string>` headers [VERIFIED: TryMatchRequest.java, TryMatchPanel.tsx].

### Anti-Patterns to Avoid

- **Truncate only in UI:** DB still holds secrets; seed lies [CITED: PITFALLS]
- **Re-read servlet InputStream in finalizeLog:** stream already consumed by `RequestBodyReader` [VERIFIED: filter flow]
- **Overload `requestBodyTruncated` for persist cap:** breaks Phase 7 semantics [CITED: CONTEXT D-07]
- **Return full bodies on `GET /api/logs` list:** bulk exfil [CITED: CONTEXT D-14]
- **Hardcode Phase 18 Alert after full snapshot seed:** trust/bug reports [CITED: PITFALLS Pitfall 6]
- **Sync DB write on dispatch thread:** keep async enqueue [VERIFIED: RequestLogWriter]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSON column typing | Custom serializer stack | `@JdbcTypeCode(SqlTypes.JSON)` + JSONB | Already proven on `attribution` |
| 404 contract | Ad-hoc error JSON | `EntityNotFoundException` → `GlobalExceptionHandler` ProblemDetail | Existing admin pattern |
| Async log I/O | New queue library | Existing `RequestLogWriter` | Bounded queue + retention already ship |
| Header redaction | Regex over raw HTTP | Map copy + denylist replace | Headers already normalized map |
| Completeness UX | Client-inferred flags only | Server `seedCompleteness` + `warnings[]` | Single source of truth |

**Key insight:** This phase is a **storage/policy extension** of Phase 7 logging, not a new subsystem — reuse the event→writer→API spine and only add capture/redaction/completeness at the seams.

## Common Pitfalls

### Pitfall 1: Default-on / secrets in shared DB
**What goes wrong:** Bodies + Authorization land in team H2/PG.  
**Why:** Mockoon always-on mental model; ARCHITECTURE once suggested LAN default-on.  
**How to avoid:** Ship `snapshot-enabled=false`; document LAN profile opt-in; redaction IT.  
**Warning signs:** application.yml default true; list API returns Authorization cleartext.  
[CITED: PITFALLS Pitfall 5; SUMMARY default reconciliation]

### Pitfall 2: Truncation / seed completeness lie
**What goes wrong:** Truncated body seeded as complete; or Alert still says method/path-only after full seed.  
**How to avoid:** Separate flags; server enum; Alert only when not `BODY_FULL`.  
**Warning signs:** Single boolean `hasBody`; hardcoded `LOG_SEED_INCOMPLETE_DESCRIPTION` always shown.  
[CITED: PITFALLS Pitfall 6; VERIFIED: TryMatchPanel.tsx always sets seedWarningVisible=true today]

### Pitfall 3: Match-buffer miss vs snapshot truncate confusion
**What goes wrong:** Operators think `requestBodyTruncated` means stored snapshot was cut.  
**How to avoid:** Keep both flags; UI labels distinguish 「匹配缓冲超限」 vs 「快照已截断」.  
**Warning signs:** One Tag for both.  
[CITED: CONTEXT D-07; VERIFIED: requestMetrics null-body semantics]

### Pitfall 4: List payload bulk exfil / size blowup
**What goes wrong:** Paginated log list embeds 64 KiB × N bodies.  
**How to avoid:** Flags on list; detail on expand/seed.  
[CITED: CONTEXT D-14]

### Pitfall 5: CallLogEvent record blast radius
**What goes wrong:** Adding fields breaks every constructor call site / test fixture.  
**How to avoid:** Plan a dedicated task to update `finalizeLog`, writer `toEntity`, and all test `new CallLogEvent(...)` sites; prefer optional nested `RequestSnapshotPayload` record to keep the outer signature readable [ASSUMED: nested payload is cleaner — still zero deps].

### Pitfall 6: Queue memory growth when enabled
**What goes wrong:** Larger events under load → more drops (`droppedCount`).  
**How to avoid:** Keep 64 KiB cap; monitor drops; do not raise retention without ops note.  
[CITED: ARCHITECTURE scaling notes]

## Code Examples

### Capture sketch (prescriptive)

```java
// Source: derived from MockDispatchFilter.finalizeLog + CONTEXT D-06/D-09
// [ASSUMED] exact helper name — planner may inline

RequestSnapshotPayload snapshot = null;
if (snapshotEnabled && matchRequest != null) {
    Map<String, List<String>> query = matchRequest.queryParams();
    Map<String, String> headers = redactHeaders(matchRequest.headers(), redactNames);
    String bodyText = null;
    boolean snapshotTruncated = false;
    BodySnapshot body = matchRequest.bodySnapshot();
    if (body != null && body.decodedText() != null) {
        String text = body.decodedText();
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        if (utf8.length > snapshotBodyMaxBytes) {
            // truncate by UTF-8 bytes, not char count — avoid splitting multibyte chars carefully
            bodyText = truncateUtf8(text, snapshotBodyMaxBytes);
            snapshotTruncated = true;
        } else {
            bodyText = text;
        }
    }
    snapshot = new RequestSnapshotPayload(query, headers, bodyText, true, snapshotTruncated);
}
```

### Config (application.yml)

```yaml
# [CITED: CONTEXT D-01/D-02] — add under existing mock.logs
mock:
  logs:
    snapshot-enabled: ${MOCK_LOG_SNAPSHOT_ENABLED:false}
    snapshot-body-max-bytes: ${MOCK_LOG_SNAPSHOT_BODY_MAX_BYTES:65536}
    # optional discretion:
    # snapshot-redact-headers: ${MOCK_LOG_SNAPSHOT_REDACT_HEADERS:}
```

### Try Match seed flow (frontend)

```typescript
// Source: upgrade of TryMatchPanel.handleLogSeed [VERIFIED: TryMatchPanel.tsx]
const page = await listLogs({ endpointId, page: 1, size: 20 })
const newest = page.content[0]
if (!newest) { /* empty message */ return }
const detail = await getLog(newest.id) // NEW
form.setFieldsValue({
  method: detail.method,
  path: detail.normalizedPath,
  query: mapToKv(detail.requestQuery),
  headers: mapToKv(detail.requestHeaders),
  body: detail.requestBodyText ?? '',
})
setSeedWarningVisible(detail.seedCompleteness !== 'BODY_FULL')
setSeedWarningText(warningCopy(detail.seedCompleteness, detail.warnings))
```

### Recommended Chinese Alert copy (discretion)

| Level | Suggested description |
|-------|------------------------|
| `METHOD_PATH_ONLY` | Keep Phase 18: 调用日志仅保存方法与路径，未包含 Query / Header / Body… |
| `QUERY_HEADERS` | 已填充 Query / Header，但无完整 Body（可能因快照关闭、匹配缓冲超限或请求无体）。回放结果可能与线上不一致。 |
| `BODY_PARTIAL` | 已填充请求快照，但 Body 已截断（「已截断」）。完整分支规则可能无法复现。 |
| `BODY_FULL` | No warning Alert |

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Phase 7: never store body/headers/query | Opt-in truncated snapshot | Phase 20 / TRY-F01 | Deliberate privacy contract revision (D-04) |
| Phase 18: method/path seed + fixed Alert | Completeness-aware seed | Phase 20 | Honest full/partial replay |
| Mockoon always-on full UI logs | Shared-server default-off + cap | Product lock | Safer multi-user deploy |
| ARCHITECTURE “default on for LAN” | Deploy profile only | SUMMARY reconciliation | Product yml default stays false |

**Deprecated/outdated:**
- Phase 7 javadoc “bodies never stored / no redaction” as absolute — revise for opt-in path only [CITED: CONTEXT D-04]
- Hardcoded forever `LOG_SEED_INCOMPLETE_DESCRIPTION` as sole seed UX [CITED: CONTEXT D-12]

## Discretion Recommendations (for planner)

| Topic | Recommendation |
|-------|----------------|
| Extra redact headers property | **Yes, optional** `mock.logs.snapshot-redact-headers` (comma-separated), default empty; always union with fixed four names — cheap and Mockoon-aligned without expanding SNAP-02 scope |
| Call Logs secondary seed CTA | **Skip** for MVP — panel CTA satisfies SNAP-03; expand detail view is enough |
| `GET /api/logs/{id}` missing | `EntityNotFoundException("Request log not found: " + id)` → existing 404 ProblemDetail |
| Body column type | Prefer `CLOB`/`TEXT` as in ARCHITECTURE sketch; verify with H2 IT + existing PG Testcontainers profile if present |
| UTF-8 truncate | Truncate by **byte** length ≤ `snapshot-body-max-bytes`, ending on a valid UTF-8 boundary |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Nested `RequestSnapshotPayload` on `CallLogEvent` is preferred over a long flat record | Pitfalls / Code Examples | Planner may choose flat fields; either OK if tests updated |
| A2 | Match-buffer miss (null BodySnapshot) maps to `QUERY_HEADERS` when snapshot otherwise present | Pattern 3 | Product may want stronger warning copy only |
| A3 | CLOB/TEXT body column is portable enough under H2 MODE=PostgreSQL + Hibernate validate | Standard Stack | May need PG IT adjustment of columnDefinition |
| A4 | Optional secondary redact-headers property is worth including | Discretion | Slightly more config surface than fixed-four-only |
| A5 | Playwright E2E not required if Vitest+IT cover SNAP-03 | Validation | automated-testing allows Playwright for journeys — planner may still add one smoke |

## Open Questions (RESOLVED)

1. **UTF-8 truncation algorithm detail**
   - What we know: Cap is bytes (65536), body stored as text [CITED: D-02]
   - What's unclear: Exact boundary handling for multibyte chars / unpaired surrogates
   - Recommendation: Implement byte-safe truncate helper with unit tests; do not use naive `substring(0, 65536)` on Java chars
   - RESOLVED: Plan `20-02` implements UTF-8 byte-safe truncate in `RequestSnapshotCapture` with unit tests; no char-based `substring` for the body cap.

2. **Header multi-value loss**
   - What we know: Filter stores `Map<String,String>` via `request.getHeader(name)` (first value) [VERIFIED: headers()]
   - What's unclear: Whether seed fidelity needs all values
   - Recommendation: Accept single-value headers (matches today’s match engine); out of scope to change matching
   - RESOLVED: Plans keep single-value headers (match engine parity); multi-value header fidelity deferred / out of scope for Phase 20.

3. **Graph context**
   - `.planning/graphs/graph.json` absent — no graphify relationships available this session [VERIFIED: ls]
   - RESOLVED: No graphify dependency; planning proceeds from CONTEXT + RESEARCH + codebase patterns only.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 (toolchain) | Compile/tests | ✓ via toolchains intent; ✗ default PATH java=8 | PATH shows 8; pom requires 21 | Use Maven toolchains / set JAVA_HOME to 21 before `mvn` |
| Apache Maven | Backend verify | ✓ | 3.9.3 | — |
| Node.js | Vitest | ✓ | v24.5.0 | — |
| Docker/Podman | PG Testcontainers `*IT` (if used) | Podman present on machine [ASSUMED from Programs list] | — | H2 mem ITs cover most SNAP cases; PG IT if already in suite |

**Missing dependencies with no fallback:**
- If JDK 21 toolchain not configured on the agent host, failsafe/surefire will fail — planner should note JAVA_HOME/toolchain prerequisite in Wave 0 verify step (not a product blocker).

**Missing dependencies with fallback:**
- PG Testcontainers — H2 `MODE=PostgreSQL` mem IT is the primary SNAP path (same as existing `RequestLogIT`).

Step 2.6 note: Phase is mostly code/config; external runtime deps are the existing Java/Node toolchain only.

## Validation Architecture

> `workflow.nyquist_validation` is **true** in `.planning/config.json` [VERIFIED: config.json].

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter via `spring-boot-starter-test` + Maven Failsafe `*IT`; Vitest ^4.1.9 + RTL |
| Config file | `pom.xml` (surefire excludes `*IT`; failsafe includes `*IT`); `mock-board-ui/vitest.config.ts` (`maxWorkers=1`, `pool=threads`) |
| Quick run command | `mvn -q -Dtest=RequestLogWriterTest,RequestSnapshotCaptureTest test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` |
| Full suite command | `mvn -q verify` && `cd mock-board-ui && npm test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SNAP-04 | Default off → no body/query/headers persisted | IT | `mvn -q -Dit.test=RequestLogIT#snapshotDisabled_storesNoBody verify` (name TBD) | ❌ Wave 0 — extend `RequestLogIT` |
| SNAP-01 | Enabled + body > 64 KiB → truncated flag + length ≤ cap | IT / unit | Writer/capture unit + IT | ❌ Wave 0 |
| SNAP-01 | Truncation metadata on list/detail | IT + Vitest | API assert flags; CallLogsPage Tag | ❌ Wave 0 |
| SNAP-02 | Authorization/Cookie not plaintext in DB/detail | IT | Enable snapshot; send Auth header; assert `[REDACTED]` | ❌ Wave 0 |
| SNAP-03 | Detail returns seedCompleteness/warnings | IT / API | `GET /api/logs/{id}` | ❌ Wave 0 — no GET by id today [VERIFIED: RequestLogController] |
| SNAP-03 | Panel seed fills KV/body; Alert branches | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx` | ⚠️ Partial — method/path+incomplete exists; needs snapshot branches [VERIFIED: TryMatchPanel.test.tsx] |
| SNAP-03 | Flag-off / absent snapshot keeps incomplete Alert | Vitest | same | ⚠️ Update existing test |
| SNAP-04/01 | Retention still deletes rows (snapshot columns go with parent) | IT | Existing retention IT + assert no orphan requirement | ✅ extend `RequestLogIT` retention nested tests |

### Sampling Rate

- **Per task commit:** quick unit + targeted Vitest file(s)
- **Per wave merge:** `mvn -q test` + relevant `*IT` + `vitest run` for touched components
- **Phase gate:** `mvn verify` + `npm test` green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] Backend helper unit test file for redact + UTF-8 truncate (e.g. `RequestSnapshotCaptureTest.java`)
- [ ] Extend `RequestLogIT` (admin) with DynamicPropertySource cases: snapshot off / on / oversize / Auth header
- [ ] `GET /api/logs/{id}` API tests (404 ProblemDetail + detail payload)
- [ ] Extend `TryMatchPanel.test.tsx` for `getLog` mock + BODY_FULL / BODY_PARTIAL / METHOD_PATH_ONLY Alert matrix
- [ ] Extend `CallLogsPage.test.tsx` for truncation Tag + detail fetch on expand
- [ ] Update all `new CallLogEvent(...)` fixtures after record shape change
- [ ] Revise `RequestLog` javadoc in same change as schema (D-04) — documentation, not a test gap

Existing infrastructure covers frameworks; **feature-specific tests are missing** (expected for unstarted phase).

## Security Domain

> `security_enforcement` enabled; ASVS level 1 in config [VERIFIED: .planning/config.json].

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin auth still deferred (AUTH-ADMIN) |
| V3 Session Management | no | — |
| V4 Access Control | partial | Admin API remains open LAN model; list/detail split reduces bulk dump |
| V5 Input Validation | yes | Cap body bytes; UUID path id for detail; no new free-form script surface |
| V6 Cryptography | no | Redaction is omit/mask, not encryption |
| V7 / V16 Logging | **yes** | Opt-in; header redact; truncate; retention FIFO; document body residual risk [CITED: OWASP ASVS 7.1 / 16.2.5; Logging Cheat Sheet] |

### Known Threat Patterns for request snapshot logging

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Cleartext Authorization/Cookie in DB | Information Disclosure | Write-time denylist → `[REDACTED]` [CITED: D-09; Mockoon] |
| Body passwords/PII in snapshot | Information Disclosure | Default-off + 64 KiB + operator docs; no field redaction (D-10) |
| Bulk exfil via list API | Information Disclosure | Metadata-only list; detail by id [CITED: D-14] |
| Unbounded body → disk fill | Denial of Service | Persist ceiling + existing retention-limit |
| Log injection via body/headers | Tampering | Store as JSON/text fields (not concatenated log lines); UI render as text |
| Accidental default-on in shared deploy | Elevation of privilege / Disclosure | Product default `false`; env opt-in only |

## Sources

### Primary (HIGH confidence)
- Codebase: `MockDispatchFilter`, `CallLogEvent`, `RequestLog`, `RequestLogWriter`, `RequestLogController`, `RequestBodyReader`, `TryMatchPanel`, `logs.ts`, `V3`/`V4` migrations, `application.yml`, `GlobalExceptionHandler`
- `.planning/phases/20-request-snapshot/20-CONTEXT.md` — locked D-01..D-17
- `.planning/REQUIREMENTS.md` SNAP-01..04; `.planning/ROADMAP.md` Phase 20
- `.planning/research/{SUMMARY,ARCHITECTURE,FEATURES,PITFALLS,STACK}.md`
- [Mockoon Requests logging](https://mockoon.com/docs/latest/logging-and-recording/requests-logging/) — full tx optional; sensitive header redaction list; disk warning [CITED + fetched]

### Secondary (MEDIUM confidence)
- OWASP ASVS V7.1 / V16.2.5 + Logging Cheat Sheet — do not log credentials cleartext; prefer omit/mask; short retention [CITED: asvs.dev / cheatsheetseries.owasp.org]
- FEATURES.md Mockoon/WireMock journal comparison for TRY-F01 positioning

### Tertiary (LOW confidence)
- Exact H2 `CLOB` vs PostgreSQL `TEXT` Hibernate mapping without running migration IT this session [ASSUMED A3]
- classify-confidence seam returned LOW for webfetch even with `--verified`; treated official Mockoon page as HIGH via direct fetch content

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — zero new deps; Flyway/JPA/Vitest paths verified in repo
- Architecture: **HIGH** — capture seam and API split verified against code + locked CONTEXT
- Pitfalls: **HIGH** — aligned with milestone PITFALLS + observed Phase 18 Alert always-on bug risk

**Research date:** 2026-08-04  
**Valid until:** 2026-09-03 (30 days — stable in-repo patterns)

**Graph:** no `.planning/graphs/graph.json` — skipped graphify queries.
