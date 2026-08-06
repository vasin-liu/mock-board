# Phase 22: Confirmed Live Send - Context

**Gathered:** 2026-08-05
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.3 research + LIVE-01..04 + Phase 18/20/21 locks)

<domain>
## Phase Boundary

Deliver **confirmed live send** from Matching Studio Try Match: operators can explicitly confirm a secondary「真发」that hits **this service’s mock plane** (loopback), writing call logs and applying configured faults/delays/scripts — while **evaluate-only remains the default primary CTA** with zero mock-plane traffic and zero new call-log writes (Phase 18 contract preserved).

**In scope:** LIVE-01, LIVE-02, LIVE-03, LIVE-04 — separate `POST /api/endpoints/try-match/live` + server `confirm:true` gate; `TryMatchLiveSender` loopback to `127.0.0.1:{mock.port}`; Ant Design Modal listing side effects; dirty/create form disables live (saved registry only); live result + evaluate `branchId` correlation; Vitest confirm/in-flight + MockMvc/failsafe ITs (live side effects + evaluate still dry).

**Out of scope:** Changing evaluate near-miss / snapshot capture semantics (Phases 20–21 done); browser-direct fetch to mock port; mutating `RouteRegistry` for draft live; full multi-endpoint sibling `scope=live` overlay as drawer default; MATCH-F08-LOG / NEAR-F01; admin Settings for live knobs; new Maven/npm dependencies; making「运行试匹配」perform live send.

</domain>

<decisions>
## Implementation Decisions

### Confirm gate & API boundary (LIVE-01, LIVE-02, LIVE-04)
- **D-01:** Keep **`POST /api/endpoints/try-match`** evaluate-only forever for this milestone. Add a **separate** **`POST /api/endpoints/try-match/live`**. Do **not** overload evaluate with a boolean/defaultable live flag (Pitfall 1).
- **D-02:** Live request **requires** `confirm: true` (JSON boolean). Missing/false → **`400` ProblemDetail**. UI Modal alone is insufficient — server gate is mandatory.
- **D-03:** Evaluate path must continue to: never enter `MockDispatchFilter`, never schedule faults/delays/timeouts, never render template/script, **never write `request_log`**. Regression IT: evaluate → zero new call-log rows / no DelayScheduler interaction (LIVE-04 / Phase 18 D-02).

### Saved-only scope & dirty gate (LIVE-02)
- **D-04:** Live send uses **saved live registry only**. Reject `scope=draft` / draft payload on the live endpoint. Create-mode without `endpointId` / unsaved endpoint → live CTA **disabled**.
- **D-05:** When EndpointDrawer Form is **dirty**, disable live CTA (or force「先保存」). Show Chinese warning that 真发 hits **已保存配置**, not unsaved draft. Evaluate remains **draft-first** (Phase 18 D-04).
- **D-06:** Do **not** hot-patch `RouteRegistry` for panel experiments. Do **not** default drawer live to multi-route sibling overlay. Label live outcomes **已保存配置 · mock 面**.

### Loopback transport & response (LIVE-03)
- **D-07:** Implement **`TryMatchLiveSender`**: after confirm validation, send sample via Spring **`RestClient`** (or equivalent Boot 4 client) to **`127.0.0.1:{mock.port}`** only — host fixed to loopback (SSRF-safe). Reuses full `MockDispatchFilter` path (match → render/script → delay/fault → `RequestLogWriter`). **No** SPA browser `fetch` to mock port (Pitfall 9).
- **D-08:** Bound wait with `timeoutMs` (client optional; server-enforced cap, research ≤ **30s**). On timeout/fault beyond wait: return partial diagnostic + warning; log row may still appear asynchronously.
- **D-09:** Live response includes: HTTP status, content-type, **body preview (truncated)**, duration, optional soft `requestLogId` / log hint if synchronously discoverable — not a hard dependency on sync log id. Live-created logs use the **same** snapshot/writer policy as external mock traffic (no special-case full-body persist when snapshot off — Pitfall 10).
- **D-10:** Parity / correlation: after save, evaluate `branchId` ≡ live-send log `branchId` ≡ direct mock-port hit for the same sample (LIVE-03). Panel shows live result beside prior evaluate outcome for operator parity check.

### Panel Modal / CTA hierarchy (LIVE-01)
- **D-11:** Preserve locked evaluate chrome: title lineage **试匹配（不发真实请求）** and primary CTA **运行试匹配**. Live is a **secondary** destructive-styled control (e.g.「真发到 Mock 面」) that opens an Ant Design **Modal** listing side effects before calling live API: 写调用日志、可能触发延迟/超时/RST/畸形故障、执行模板或脚本. Show resolved mock target (loopback host + `mock.port`) and method/path in the Modal.
- **D-12:** Disable live CTA while request in-flight; Modal OK must not double-submit (Pitfall 7). Client: `postTryMatchLive` in `tryMatch.ts`; Vitest covers confirm gate before API call + dirty disable. Zero new npm/Maven deps.

### Testing
- **D-13:** Required: MockMvc/failsafe — `confirm` missing → 400; confirmed live → call log written + optional fault; evaluate still zero logs; loopback host not open to arbitrary URLs. Frontend Vitest — Modal side-effect copy, dirty disables live, in-flight guard, evaluate CTA unchanged. Prefer JDK 21 + scoped failsafe (skip frontend package) patterns from Phase 20/21. Playwright optional if already cheap.

### Claude's Discretion
- Exact Chinese Modal title/body strings and secondary button label (must list the three side-effect classes).
- Exact ProblemDetail `type`/`title` for missing confirm / draft rejected / timeout.
- Whether soft log deep-link (`requestLogId` / “打开调用日志”) ships in v2.3 or is P2 stretch after parity IT.
- Body-preview truncate size for live response echo.
- Exact `timeoutMs` default (e.g. 5s) within the ≤30s cap.

### Auto-selection log
```
[--auto] Selected all gray areas: Confirm gate & API boundary, Saved-only / dirty gate, Loopback transport & live response, Panel Modal / CTA hierarchy.
[auto] Confirm gate — Q: Separate live endpoint vs flag on evaluate? → Selected: "POST /api/endpoints/try-match/live + confirm:true; evaluate stays dry" (recommended — ARCHITECTURE Pattern 3 + Pitfall 1 + LIVE-01/02/04)
[auto] Dirty scope — Q: Draft live vs saved-only? → Selected: "Saved registry only; dirty/create disables live; evaluate stays draft-first" (recommended — Pitfall 2 + LIVE-02)
[auto] Transport — Q: Browser fetch vs admin loopback? → Selected: "TryMatchLiveSender RestClient → 127.0.0.1:mock.port; truncated preview + soft log hint" (recommended — Pattern 3 + Pitfall 9)
[auto] Panel CTA — Q: Primary vs secondary? → Selected: "Evaluate primary; Modal-confirmed secondary 真发; in-flight guard" (recommended — LIVE-01 + FEATURES MATCH-F06)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth; confirmed live send
- `.planning/REQUIREMENTS.md` — LIVE-01..LIVE-04
- `.planning/ROADMAP.md` — Phase 22 goal + four success criteria
- `.planning/STATE.md` — Phase 21 verified; Phase 22 discuss/plan next

### Research (v2.3)
- `.planning/research/SUMMARY.md` — Phase 22 deliverables; separate endpoint + confirm; evaluate primary CTA
- `.planning/research/ARCHITECTURE.md` — Pattern 3 loopback live send; contract sketch; data flow C; Anti-Pattern 1
- `.planning/research/FEATURES.md` — MATCH-F06 table stakes; hybrid dry-run + confirmed live
- `.planning/research/PITFALLS.md` — Pitfalls 1, 2, 7, 9, 10, 11 (confirm, draft, double-submit, CORS, snapshot policy)
- `.planning/research/STACK.md` — zero new deps; RestClient + Ant Design Modal

### Prior phase context
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-CONTEXT.md` — evaluate-only; draft-first; no MockDispatchFilter; locked title/CTA
- `.planning/phases/20-request-snapshot/20-CONTEXT.md` — snapshot opt-in; live logs must not bypass policy
- `.planning/phases/21-panel-near-miss/21-CONTEXT.md` / `21-VERIFICATION.md` — panel UX stable; nearMisses evaluate-only; live deferred here

### Code
- `src/main/java/com/mockboard/admin/TryMatchController.java` — add `/try-match/live`
- `src/main/java/com/mockboard/admin/TryMatchService.java` — evaluate remains dry; delegate live
- `src/main/java/com/mockboard/admin/dto/TryMatchRequest.java` / `TryMatchResponse.java` — evaluate DTOs (do not live-overload)
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — live must traverse; evaluate must not
- `src/main/java/com/mockboard/config/DualConnectorConfig.java` / `MockDispatchFilterConfig.java` — `mock.port`
- `mock-board-ui/src/components/TryMatchPanel.tsx` — Modal + secondary CTA
- `mock-board-ui/src/api/tryMatch.ts` — `postTryMatchLive`
- `mock-board-ui/src/components/EndpointDrawer.tsx` — dirty / endpointId props
- `.cursor/rules/automated-testing.mdc`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `TryMatchController` / `TryMatchService.evaluate` — leave dry; add live route + `TryMatchLiveSender`
- `TryMatchPanel` — primary「运行试匹配」+ near-miss list; add secondary live + Modal
- `tryMatch.ts` `postTryMatch` — parallel `postTryMatchLive`
- Dual-connector `mock.port` (default 8081) — loopback target
- `MockDispatchFilter` + `RequestLogWriter` — real side-effect path for confirmed live
- Phase 18/21 Attribution / nearMisses — evaluate result remains for parity comparison with live `branchId`

### Established Patterns
- Dual-plane: admin on `server.port`; mock on `mock.port`; admin must not swallow mock routes
- Evaluate-only: no dispatch, no log writes (Phase 18 D-02) — LIVE-04 regression
- Ant Design Form dirty / Chinese copy / Vitest `--maxWorkers=1 --pool=threads`
- Zero new dependencies

### Integration Points
- New live endpoint beside existing try-match; new DTO `TryMatchLiveRequest`/`TryMatchLiveResponse` preferred over polluting evaluate DTOs
- Panel: dirty flag + `endpointId` from EndpointDrawer; Modal before live POST
- Call Logs may refresh after live (soft); snapshot columns only when `mock.logs.snapshot-enabled`

</code_context>

<specifics>
## Specific Ideas

- Locked API path: `POST /api/endpoints/try-match/live` with `{ confirm: true, sample, timeoutMs? }`
- Locked side-effect list in Modal: 写调用日志 / 可能延迟或故障 / 执行脚本或模板
- Locked host: loopback only (`127.0.0.1` / `localhost` equivalent) — never open URL from client
- Evaluate title/CTA copy stays; live must not replace primary CTA

</specifics>

<deferred>
## Deferred Ideas

- Live→call-log deep-link polish as P2 stretch if soft `requestLogId` proves flaky
- Browser-direct mock-port send + CORS (rejected for v2.3)
- Draft-mutating live / temporary registry swap (rejected — Pitfall 2)
- MATCH-F08-LOG near-miss on call-log detail / NEAR-F01 mock 404 near-miss
- Admin Settings UI for live timeout / enablement
- Multi-endpoint sibling live scoring as drawer default

</deferred>

---

*Phase: 22-Confirmed Live Send*
*Context gathered: 2026-08-05*
