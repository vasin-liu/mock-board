# Phase 18: Try-match / dry-run - Context

**Gathered:** 2026-07-31
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.2 research + REQUIREMENTS locks)

<domain>
## Phase Boundary

Deliver **evaluate-only try-match** for Matching Studio: wire the Phase 17 `TryMatchPanel` shell to an admin dry-run API so users can paste a sample request or seed from a recent call-log row, run match against the endpoint under edit (prefer unsaved drawer draft), and see predicted hit branch (or miss/default) plus attribution consistent with call logs — **without** mock-plane traffic, call-log writes, or fault delay/timeout side effects.

**In scope:** TRY-01, TRY-02, TRY-03, TRY-04, TRY-05 — admin `TryMatchController`/`TryMatchService` + DTOs; extract shared indexer from `RouteRegistry` for draft parity; UI paste + log seed + run + result display; Vitest + MockMvc/IT (branch-id parity with live match where feasible).

**Out of scope:** OR assert groups (OR-* → Phase 19); panel live「真发」to mock plane (MATCH-F06); Flyway request-body/query/header snapshots on `request_log` (TRY-F01 Future); script/template body preview; fault/delay/timeout execution; new npm/Maven deps; rewriting MatchingRuleFields mappers.

</domain>

<decisions>
## Implementation Decisions

### Admin dry-run API contract (TRY-01, TRY-05)
- **D-01:** Add **`POST /api/endpoints/try-match`** (collection-level, not nested under `{id}`). Request body carries `sample` (method, path, query, headers, body) plus match target (`draft` payload and/or `endpointId`). Response returns hit/miss outcome, winning `branchId` / default / no-match, and **`AttributionPayload`** from `AttributionBuilder` (same shape as call logs). Cap sample body size using existing request-body limits; reject oversized with ProblemDetail.
- **D-02:** Dry-run **must** build `MatchRequest` and call the same **`RoutingTable.matchContext` / `BranchSelector` / `BodyMatcher`** path as mock dispatch. **No** client-side JsonPath / assert eval. **Never** enter `MockDispatchFilter`; **never** schedule faults/delays/timeouts; **never** render template/script; **never** write `request_log`.
- **D-03:** Extract shared **`EndpointIndexer`** (or equivalent helper) from `RouteRegistry.rebuild` so draft → `IndexedEndpoint` cannot drift from live rebuild. Golden parity IT: same fixture request → dry-run `branchId` ≡ mock-plane hit for that endpoint config.

### Draft vs saved config (TRY-02)
- **D-04:** Inside EndpointDrawer, try-match is **draft-first**: when the form has endpoint config (create or dirty edit), send `scope: "draft"` with the current Form-mapped endpoint config and evaluate against an **ephemeral single-endpoint** `RoutingTable` (ignore sibling routes for branch clarity). Label result source as **未保存草稿** when draft was used.
- **D-05:** When no draft payload is sent (e.g. saved-only fallback), use `scope: "endpoint"` + `endpointId` against a live-table constraint to that endpoint’s current registry entry; label **已保存**. Do **not** default drawer try-match to full multi-endpoint `live` scoring (sibling priority overlay) — that remains optional later / logs-page tooling, not Phase 18 drawer default.

### Result surface (TRY-03)
- **D-06:** Panel shows: predicted hit **branch** (id + display name/order if available), miss / default-branch outcome, and attribution fields (`explanation`, `scoringNarrative`, matched query/header/body rule strings) using the **same vocabulary** as call-log detail — reuse `AttributionPayload` types from `api/logs.ts`; do not invent a parallel “原因” string builder in React.
- **D-07:** Optional lightweight meta only: HTTP status code configured on the winning branch (config preview). **No** response-body preview, script/template render, or fault simulation in Phase 18.

### Log seed (TRY-04) — no TRY-F01 snapshot
- **D-08:** Seed from recent call-log rows via existing **`GET /api/logs`** (filter by `endpointId` when editing a saved endpoint). Prefill **at least method + path** (`normalizedPath`). Show a Chinese **Alert** when query/headers/body are unavailable for full replay; include API `warnings[]` (or equivalent) so UI and server agree. User pastes missing dimensions manually before run.
- **D-09:** **Do not** add Flyway/`RequestLog` request snapshot columns in Phase 18 — **TRY-F01 stays Future**. Honest partial seed + warning satisfies TRY-04 without privacy/schema expansion.

### TryMatchPanel UI (mount contract from Phase 17)
- **D-10:** Keep locked title **试匹配（不发真实请求）** and `data-testid="try-match-panel"`. Replace Empty placeholder with: sample editors (method, path, query, headers, body), log-seed control, enabled **运行试匹配** (disabled only while request in flight / missing required method+path), and result region. Props from `EndpointDrawer`: draft config getter / form values, optional `endpointId`, dirty vs saved hint.
- **D-11:** Zero new npm/Maven dependencies — Ant Design form controls + existing Monaco/textarea patterns for body; new thin `api/tryMatch.ts` client only.

### Testing
- **D-12:** Backend: MockMvc (or WebTestClient) for try-match contract + failsafe IT proving no log write and branch-id parity vs mock hit. Frontend: Vitest + RTL on `TryMatchPanel` (paste → run mock → attribution render; log seed warning; run CTA enablement) and keep EndpointDrawer studio tab gates green. Prefer existing `--maxWorkers=1 --pool=threads` host pattern. Playwright optional unless already cheap.

### Claude's Discretion
- Exact query/header paste UX (KV rows vs raw text) — prefer simple Ant Design Form lists consistent with MatchingRuleFields density.
- Whether create-mode (no `endpointId`) hides log-seed or shows global recent logs with clear “仅方法/路径” warning.
- Exact ProblemDetail type/title strings for oversized body / invalid sample.
- Whether `scope: "live"` is implemented in the API for future use but unused by drawer UI in Phase 18.

### Auto-selection log
```
[--auto] Selected all gray areas: Admin API path & match engine, Draft vs saved scope, Result / attribution surface, Log seed completeness, TryMatchPanel UX wiring.
[auto] Admin API — Q: Path and engine? → Selected: "POST /api/endpoints/try-match + shared matchContext; no MockDispatchFilter" (recommended)
[auto] Draft scope — Q: Sibling-aware live vs draft-only ephemeral? → Selected: "Draft-first ephemeral single-endpoint; endpoint scope for saved fallback; no drawer live multi-route default" (recommended)
[auto] Results — Q: Attribution only vs body preview? → Selected: "Hit branch + AttributionPayload (+ optional status meta); no render/faults" (recommended)
[auto] Log seed — Q: Partial seed + warnings vs Flyway snapshot? → Selected: "Partial method/path seed + Chinese Alert/warnings[]; TRY-F01 deferred" (recommended — REQUIREMENTS)
[auto] Panel UX — Q: How wire shell? → Selected: "Keep locked title/testid; paste + log seed + run + result; props from drawer" (recommended)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.2 Matching Studio; try-match = paste/log, no live send
- `.planning/REQUIREMENTS.md` — TRY-01..TRY-05; TRY-F01 deferred; zero new deps for try-match
- `.planning/ROADMAP.md` — Phase 18 goal + success criteria
- `.planning/STATE.md` — Phase 17 mount contract; deferred MATCH-F06 / TRY-F01

### Research (W2)
- `.planning/research/SUMMARY.md` — W2 deliverables; research flags (path, snapshot, scopes)
- `.planning/research/ARCHITECTURE.md` — Pattern 1 admin dry-run; Pattern 4 log seed ≠ live send; `POST /api/endpoints/try-match` sketch; EndpointIndexer extract
- `.planning/research/PITFALLS.md` — Pitfall 1 dual matcher; Pitfall 6 match-only (no faults/logs); Pitfall 7 incomplete log replay; Pitfall 8 draft vs saved labeling

### Prior phase context
- `.planning/phases/17-matching-studio-drawer-ia/17-CONTEXT.md` — D-08/D-09 shell: locked title, testid, no API in 17
- `.planning/phases/17-matching-studio-drawer-ia/17-03-SUMMARY.md` — TryMatchPanel mount contract

### Code (integration points)
- `mock-board-ui/src/components/TryMatchPanel.tsx` — shell to replace
- `mock-board-ui/src/components/EndpointDrawer.tsx` — Form draft + 试匹配 tab host
- `mock-board-ui/src/api/logs.ts` — `AttributionPayload`, `RequestLogEntry`, list logs
- `src/main/java/com/mockboard/engine/routing/RoutingTable.java` — `matchContext`
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — rebuild/index extract source
- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — shared attribution
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — must not be called by try-match
- `src/main/java/com/mockboard/domain/RequestLog.java` — no snapshot fields in Phase 18

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `TryMatchPanel` + `data-testid="try-match-panel"` + locked Chinese title — Phase 18 fills content
- `AttributionPayload` / log list API already in UI (`api/logs.ts`)
- `RoutingTable.matchContext`, `AttributionBuilder.build`, `MatchRequest` — production match path
- Endpoint Form mappers in `EndpointDrawer` — source for draft payload

### Established Patterns
- Admin REST under `/api/...` with ProblemDetail errors
- Dual-plane: admin never hits mock port for “match only”
- Vitest RTL + MockMvc/failsafe; Chinese UI copy; Ant Design Form/Drawer

### Integration Points
- Wire panel under existing 试匹配 tab; pass draft from Form
- New `TryMatchController` beside other admin controllers; client `api/tryMatch.ts`
- Extract indexer so draft indexing ≡ `RouteRegistry.rebuild`
- Phase 19 will extend attribution strings for OR — keep response shape extensible (`AttributionPayload`)

</code_context>

<specifics>
## Specific Ideas

- Locked chrome copy: **试匹配（不发真实请求）**; primary CTA **运行试匹配**
- Result source labels: **未保存草稿** / **已保存**
- Log incomplete warning must state that query/headers/body need manual paste for full branch rules
- Research path sketch `POST /api/endpoints/try-match` is the locked API path (D-01)

</specifics>

<deferred>
## Deferred Ideas

- OR assert groups + OR-aware attribution strings → Phase 19
- Request snapshot on call logs for one-click full replay → TRY-F01 Future
- Panel live send to mock plane → MATCH-F06 Future
- Drawer try-match against full live multi-endpoint sibling priority → later / logs tooling
- Response body / script/template preview mode → Future
- Near-miss ranking / boolean AST → Future

</deferred>

---

*Phase: 18-Try-match / dry-run*
*Context gathered: 2026-07-31*
