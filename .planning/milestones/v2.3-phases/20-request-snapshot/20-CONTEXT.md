# Phase 20: Request Snapshot - Context

**Gathered:** 2026-08-04
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.3 research + SNAP-01..04 locks + Phase 7/18 patterns)

<domain>
## Phase Boundary

Deliver **optional truncated request snapshots** on mock-plane call logs so operators can one-click seed Try Match with method, path, query, headers, and body when capture is enabled — with honest truncation metadata, sensitive-header redaction at persist time, and **default-off** capture on shared deployments.

**In scope:** SNAP-01, SNAP-02, SNAP-03, SNAP-04 — Flyway additive columns on `request_log`; extend `CallLogEvent` / `RequestLog` / writer / DTOs; capture from in-memory `MatchRequest` in `MockDispatchFilter.finalizeLog`; `mock.logs.snapshot-*` config (default off, ~64 KiB body cap); header redaction at write; log API + `TryMatchPanel` seed upgrade with `seedCompleteness` / warnings; Call Logs UI truncation visibility; Vitest + MockMvc/failsafe ITs (default-off, truncate, redaction, seed warnings).

**Out of scope:** Panel near-miss (NEAR-* → Phase 21); confirmed live send (LIVE-* → Phase 22); body field-level redaction; response-body journaling; per-endpoint snapshot toggle UI; admin Settings page for snapshot knobs; MATCH-F08-LOG near-miss on log detail; new Maven/npm dependencies; rewriting evaluate-only try-match semantics.

</domain>

<decisions>
## Implementation Decisions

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

### Auto-selection log
```
[--auto] Selected all gray areas: Capture enablement surface, Header redaction policy, Seed completeness contract, Snapshot API exposure & seed UX.
[auto] Capture enablement — Q: How do operators turn snapshots on? → Selected: "Global mock.logs.snapshot-enabled=false + 64KiB yml/env only; no Settings UI / no per-endpoint toggle in Phase 20" (recommended — SNAP-04 + Phase 7 D-17)
[auto] Header redaction — Q: Denylist breadth? → Selected: "Authorization, Proxy-Authorization, Cookie, Set-Cookie at write; no body field redaction" (recommended — SNAP-02 + PITFALLS/ARCHITECTURE)
[auto] Seed completeness — Q: How replace Phase 18 Alert? → Selected: "seedCompleteness enum + warnings[]; separate requestSnapshotTruncated; panel Alert branches by level" (recommended — PITFALLS Pitfall 6)
[auto] API / seed UX — Q: List payload vs detail? → Selected: "List flags only; GET /api/logs/{id} full snapshot; TryMatchPanel list→detail seed; Call Logs show truncation metadata" (recommended — PITFALLS bulk-exfil + SNAP-03)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth; TRY-F01 optional request snapshot
- `.planning/REQUIREMENTS.md` — SNAP-01..SNAP-04; out of scope unbounded/default-on bodies
- `.planning/ROADMAP.md` — Phase 20 goal + four success criteria
- `.planning/STATE.md` — snapshot → near-miss → live order; default off; 64 KiB; redact Auth/Cookie

### Research (v2.3)
- `.planning/research/SUMMARY.md` — Phase 20 deliverables; default-off reconciliation; truncation/seed honesty risk
- `.planning/research/ARCHITECTURE.md` — Pattern 1 additive snapshot; finalizeLog capture; V5 sketch; config keys; anti-pattern unbounded/no-redaction
- `.planning/research/FEATURES.md` — TRY-F01 table stakes; opt-in + truncate; no response body; Mockoon-style header redaction
- `.planning/research/PITFALLS.md` — Pitfall 5 (secrets/opt-in/redaction); Pitfall 6 (truncation/seed completeness); list vs detail exposure
- `.planning/research/STACK.md` — zero new deps; Flyway/JPA JSONB patterns

### Prior phase context
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-CONTEXT.md` — D-08/D-09 honest partial seed; TRY-F01 deferred (now Phase 20)
- `.planning/milestones/v1.0-phases/07-call-logs-attribution/07-CONTEXT.md` — D-02–D-05 never-store-body / no redaction (deliberately revised for opt-in path); async writer; yml-only retention knobs
- `.planning/milestones/v2.2-phases/19-or-assert-groups/19-CONTEXT.md` — try-match panel stays evaluate-only; attribution reuse (no near-miss here)

### Code (integration points)
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — `finalizeLog` capture point
- `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` — `mock.logs.*` wiring
- `src/main/java/com/mockboard/logging/CallLogEvent.java` — enqueue DTO to extend
- `src/main/java/com/mockboard/logging/RequestLogWriter.java` — persist path
- `src/main/java/com/mockboard/domain/RequestLog.java` — entity + javadoc contract to revise
- `src/main/java/com/mockboard/admin/RequestLogController.java` / `RequestLogService.java` / `dto/RequestLogResponse.java` — list + new detail
- `src/main/resources/db/migration/V3__request_log.sql` / `V4__request_log_dynamic_render.sql` — schema lineage
- `mock-board-ui/src/components/TryMatchPanel.tsx` — log seed + `LOG_SEED_INCOMPLETE_DESCRIPTION`
- `mock-board-ui/src/api/logs.ts` — `RequestLogEntry` wire types
- `mock-board-ui/src/components/CallLogsPage.tsx` — expand detail / truncation display
- `.cursor/rules/automated-testing.mdc` — tests required with feature

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MockDispatchFilter.finalizeLog` — already holds match outcome + can reach `MatchRequest` buffers; enqueue-only to `RequestLogWriter`
- `CallLogEvent` / `RequestLog` / `RequestLogResponse` / `logs.ts` — additive fields pattern (see V4 dynamic-render columns)
- `TryMatchPanel` log-seed button (`try-match-log-seed`) + warning Alert (`try-match-log-seed-warning`) — upgrade fill + copy, keep testids
- `CallLogsPage` row expand — show snapshot metadata / fetch detail when present
- Existing `mock.logs.queue-capacity|batch-size|flush-interval-ms|retention-limit` config style in `MockDispatchFilterConfig`

### Established Patterns
- Dual-plane: snapshot capture is **mock-plane** logging only; try-match evaluate stays dry-run (no log writes)
- Async bounded queue writer — keep snapshot payload on the event; do not sync-DB on request thread
- Phase 18 honest incomplete seed — replace with completeness-aware copy, do not hardcode forever
- Zero new dependencies; Vitest `--maxWorkers=1 --pool=threads` host pattern preferred

### Integration Points
- Flyway next migration after V4 → entity → event → writer → admin DTO/API → UI seed + logs detail
- `RequestBodyReader.BodySnapshot` / `MatchRequest` supply body bytes/text for capped UTF-8 persist
- TryMatchPanel `listLogs` → new `getLog(id)` → form KV/body populate
- Phase 21/22 must not change this phase’s default-off or redaction contracts

</code_context>

<specifics>
## Specific Ideas

- Locked product defaults from roadmap/requirements: snapshot **off**; body cap **~64 KiB**; redact **Authorization** and **Cookie** at minimum (Phase 20 extends to Proxy-Authorization + Set-Cookie).
- Research UI language: truncation visible as **「已截断」**; seed banner must not claim method/path-only when snapshot data was applied.
- ARCHITECTURE “default on for LAN” is a **deploy profile choice**, not the shipped product default (SUMMARY reconciliation).

</specifics>

<deferred>
## Deferred Ideas

- Per-endpoint `storeRequestSnapshot` toggle / admin Settings UI for snapshot knobs
- Body JSON key denylist / field-level PII redaction
- Response body journaling
- Panel near-miss diagnostics (Phase 21)
- Confirmed live send (Phase 22)
- MATCH-F08-LOG near-miss in call-log detail
- Always-on near-miss in mock 404 bodies (NEAR-F01)

None — discussion stayed within phase scope (extras captured as deferred above)

</deferred>

---

*Phase: 20-Request Snapshot*
*Context gathered: 2026-08-04*
