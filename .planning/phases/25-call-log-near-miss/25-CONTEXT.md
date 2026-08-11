# Phase 25: Call-log Near-Miss - Context

**Gathered:** 2026-08-12
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.4 research + LOGN-01..03 + Phase 20/21/24 locks)

<domain>
## Phase Boundary

Deliver **call-log detail near-miss** isomorphic with the try-match panel: on row expand, **recompute** diagnostics from the stored request snapshot (and log identity) via the same `NearMissDiagnostics` path — with **Chinese honesty warnings** when the snapshot is missing, truncated, or multipart-opaque — **without** persisting near-miss on `request_log` and **without** changing `BranchSelector` / live winners.

**In scope:** LOGN-01, LOGN-02, LOGN-03 — extract shared `NearMissSection`; admin diagnose-from-log (or equivalent) returning the same `nearMisses[]` DTO shape as try-match; CallLogs expand UI wiring; honesty Alerts for incomplete snapshots; Vitest + backend tests proving recompute ≠ BranchSelector and no new near-miss columns.

**Out of scope:** Persist near-miss JSON on `request_log` (LOGN-F01 / anti-feature); near-miss in mock 404 bodies (NEAR-F01); changing live match selection / `BranchSelector` distance; new ranking libraries; Studio multipart authoring (Phase 24 done); FILENAME_CONTAINS; binary body equality; new Maven/npm deps.

</domain>

<decisions>
## Implementation Decisions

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

### Auto-selection log
```
[--auto] Selected all gray areas: Shared NearMissSection extract, Recompute API ownership, Expand trigger & BranchSelector freeze, Snapshot→sample reconstruction, Honesty Alert policy.
[auto] Shared UI — Q: How keep isomorphic? → Selected: "Extract NearMissSection; TryMatch + CallLogs import same component" (recommended — LOGN-01 + Pitfall 7)
[auto] Recompute — Q: Client try-match sample vs diagnose-from-log? → Selected: "Admin diagnose-from-log reuses NearMissDiagnostics; same nearMisses[] DTO" (recommended — ARCHITECTURE Pattern 2)
[auto] Trigger — Q: When compute? → Selected: "Lazy on expand only; never persist; never mock hot path / BranchSelector" (recommended — LOGN-02)
[auto] Reconstruct — Q: Multipart logs? → Selected: "Parse multipart-safe summary into MultipartPartView; never CONTAINS on boundary text" (recommended — Phase 23 D-17 + PITFALLS)
[auto] Honesty — Q: Incomplete snapshot UX? → Selected: "Chinese Alert for absent/truncated/multipart-opaque; still best-effort near-miss dims" (recommended — LOGN-03 + Phase 20 pattern)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.4; MATCH-F08-LOG isomorphic panel near-miss via recompute
- `.planning/REQUIREMENTS.md` — LOGN-01, LOGN-02, LOGN-03; LOGN-F01 / NEAR-F01 future/out of scope
- `.planning/ROADMAP.md` — Phase 25 goal + three success criteria; UI hint: yes
- `.planning/STATE.md` — Phase 24 verified; engine → Studio → log near-miss order complete after this phase

### Research (v2.4)
- `.planning/research/SUMMARY.md` — shared NearMissSection; recompute; honesty Alerts; never BranchSelector
- `.planning/research/ARCHITECTURE.md` — Pattern 2 diagnostic recompute; Pattern 3 shared NearMissSection; CallLogs seam
- `.planning/research/FEATURES.md` — F08-LOG; anti-feature persist near-miss
- `.planning/research/PITFALLS.md` — Pitfall 4 selector creep; Pitfall 5 honesty; Pitfall 7 divergent UI
- `.planning/research/STACK.md` — extract NearMissSection; zero new ranking libs

### Prior phase context
- `.planning/phases/24-matching-studio-try-match-multipart/24-CONTEXT.md` — NearMissSection extract deferred here; multipart snapshot summary exists
- `.planning/milestones/v2.3-phases/21-panel-near-miss/21-CONTEXT.md` — NearMissDiagnostics panel-only locks; K=5; DTO shape; never CallLogs in 21
- `.planning/milestones/v2.3-phases/20-request-snapshot/20-CONTEXT.md` — snapshot default off; completeness/warnings; CallLogs expand snapshot UI
- `.planning/phases/23-multipart-engine-model/23-CONTEXT.md` — multipart-safe snapshot summary; overflow honesty flags

### Code (integration points)
- `mock-board-ui/src/components/TryMatchPanel.tsx` — inline `NearMissSection` to extract
- `mock-board-ui/src/components/CallLogsPage.tsx` — expand panel; snapshot fetch pattern
- `mock-board-ui/src/components/CallLogsPage.test.tsx` — expand + snapshot tests to extend
- `src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java` — reuse analyze
- `src/main/java/com/mockboard/admin/TryMatchService.java` — reference evaluate near-miss wiring
- `src/main/java/com/mockboard/admin/dto/NearMissCandidate.java` (or equivalent) — shared DTO
- `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` — completeness / warnings
- `src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java` — multipart summary JSON shape
- `src/main/java/com/mockboard/domain/RequestLog.java` — no near-miss columns (keep)
- `.cursor/rules/automated-testing.mdc` — Vitest + backend tests required

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `NearMissSection` (private in TryMatchPanel) — extract as shared; already hides distance, uses Chinese server summaries
- `NearMissDiagnostics` + try-match evaluate path — server ranking SoT
- `CallLogsPage` expand already loads detail via `getLog` when `requestSnapshotPresent`
- Phase 20 `seedCompleteness` / Chinese warnings — honesty UX precedent
- Phase 23 multipart bodyText summary (`kind`/`overflow`/`parts`) — reconstruct Parts for diagnose

### Established Patterns
- Admin-only diagnostics; boolean BranchSelector untouched (Phase 21 golden)
- Snapshot default-off; expand honesty over false confidence (Phase 20)
- Additive DTOs; no schemaVersion bump for near-miss persistence (there is none)
- Dual-plane: mock vs admin — diagnose stays admin

### Integration Points
- Expand → fetch diagnose-from-log → honesty Alert + NearMissSection
- TryMatchPanel → import shared NearMissSection (behavior unchanged)
- Routing table for endpoint id on the log row → current config (document config-drift caveat)

</code_context>

<specifics>
## Specific Ideas

- Research build order: extract shared UI early so CallLogs cannot fork markup.
- Config may have changed since the logged call — runner-ups reflect **current** rules; historical winner on the log row is unchanged.
- When snapshot is off (common on shared servers), honesty Alert + method/path(/Q/H if present) best-effort is the product-correct outcome — not an empty silent panel.

</specifics>

<deferred>
## Deferred Ideas

- Persist near-miss on `request_log` → LOGN-F01 Future (rejected for v2.4)
- Always-on near-miss in mock 404 bodies → NEAR-F01 Future
- Historical config versioning for “near-miss as of request time” → Future
- FILENAME_CONTAINS / richer file matchers → Future
- Body field-level redaction beyond header denylist → Future

</deferred>

---

*Phase: 25-Call-log Near-Miss*
*Context gathered: 2026-08-12*
