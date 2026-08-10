# Phase 24: Matching Studio + Try-match Multipart - Context

**Gathered:** 2026-08-10
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from Phase 23 lock + v2.4 research + MPART-01/06 + TRY-01)

<domain>
## Phase Boundary

Deliver **Matching Studio multipart field-rule editing** (Chinese summary/help aligned to Phase 23 engine ops) and **try-match evaluate** that accepts multipart samples with the **same match/diagnose semantics** as the live mock plane.

**In scope:** MPART-01, MPART-06, TRY-01 — Studio body tier for `MULTIPART_FIELDS` + compact field rows; Chinese op help + rule summaries; replace stale “multipart 不支持 Body 匹配” help; extend try-match `Sample` + UI with structured parts; `TryMatchService.toBodySnapshot` builds parts-aware `BodySnapshot` (parity with `RequestBodyReader`); Vitest + backend evaluate tests proving hit/miss parity with live semantics.

**Out of scope:** Call-log isomorphic near-miss / honesty Alerts (LOGN-* → Phase 25); extract shared `NearMissSection` (Phase 25); binary file content equality; raw MIME paste / mime4j; expanding engine ops with `FILENAME_CONTAINS` / REGEX; text/raw/XML body types; persist near-miss on `request_log`.

</domain>

<decisions>
## Implementation Decisions

### Matching Studio body surface (MPART-01 / MPART-06)
- **D-01:** Add a third Body tier **`multipart`** alongside existing `whole` / `path_assert`. Selecting it emits wire `type: MULTIPART_FIELDS` + `multipartFields[]` (never mix with JSON_ASSERT / whole modes on the same rule).
- **D-02:** Field editor uses **compact Query/Header-style rows**: name + op + optional value. Operators exposed = engine lock from Phase 23: **PRESENT | EQUALS | CONTAINS | FILENAME_EQUALS**. AND across rows; first-part-wins for duplicate names (document in help).
- **D-03:** Chinese **per-row summary** (mirror `summarizeQueryRule` / assert summaries) and Collapse help via new `MULTIPART_FIELD_OP_HELP` (Phase 13/14 pattern: definition + examples from `BodyMatcherTest` / `MultipartFieldOp`).
- **D-04:** Rewrite `getBodyTabHelp()` multipart section: **remove** “multipart 请求不支持 Body 匹配”; document caps (32 parts / 64KiB / total≤body max), soft-miss on overflow, no binary equality, no raw-boundary CONTAINS.
- **D-05:** Form mappers (`toBodyRule` / `fromBodyRule`) round-trip `MULTIPART_FIELDS` ↔ `bodyTier: 'multipart'` + field list; empty list invalid on save (backend already validates — UI should block obvious empties).

### Try-match sample + evaluate parity (TRY-01)
- **D-06:** Prefer **structured parts** over raw multipart MIME paste (avoids mime4j; STACK/FEATURES). Extend `TryMatchRequest.Sample` additively with optional `parts` (name locked in planning; shape mirrors `BodySnapshot.MultipartPartView`: `name`, `file`, `submittedFilename?`, `textValue?`). Existing `body` string remains for non-multipart samples.
- **D-07:** When `parts` is non-empty (or Content-Type starts with `multipart/`), `TryMatchService` builds a **parts-aware** `BodySnapshot` (`multipartParts`, `decodedText=null`, overflow flags default false unless sample exceeds documented caps). **Do not** parse raw MIME from `body` string. Cap enforcement should reuse the same numeric limits as mock-plane yml where practical.
- **D-08:** UI: compact **multipart sample field builder** under try-match Body area (toggle or auto when editing multipart rules). Auto-ensure sample `Content-Type` is `multipart/form-data` when parts are used. Raw body textarea stays for non-multipart.
- **D-09:** Evaluate hit/miss/diagnose for multipart rules **must match** an equivalent live mock request using the same field values (backend unit/IT: build identical `BodySnapshot` / compare outcomes). Reuse `BodyMatcher` — no parallel matcher.
- **D-10:** **Live send** (`TryMatchLiveSender`): when sample has parts, send a real multipart request (Spring multipart client / MultiValueMap), not a string body. If live multipart proves costly in one plan, evaluate parity is the hard gate; live send must not silently lie (disable or error with Chinese message rather than posting raw boundary text as `application/json`).

### Ops / deferred engine expansion
- **D-11:** **Do not** add `FILENAME_CONTAINS` or REGEX multipart ops in Phase 24 — keep UI help 1:1 with Phase 23 engine. (Phase 23 deferred FILENAME_CONTAINS; still deferred.)
- **D-12:** Do **not** extract `NearMissSection` in this phase — Phase 25 owns shared panel + CallLogs.

### Testing
- **D-13:** Required automated coverage: (1) MatchingRuleFields mapper + UI rows round-trip `MULTIPART_FIELDS` (Vitest/RTL); (2) matchingHelp multipart op help + body-tab text no longer claims unsupported; (3) TryMatchPanel builds sample with `parts` and posts evaluate; (4) backend `TryMatchService` / API test: multipart sample + `MULTIPART_FIELDS` rule → same hit/miss as live-style `BodySnapshot` parts. Zero new npm/Maven deps by default.

### Claude's Discretion
- Exact TS field names / Ant Design layout for multipart tier vs sample builder.
- Whether sample wire key is `parts` vs `multipartParts` (prefer one name across FE/BE).
- How aggressively live-send multipart is implemented in the same wave vs evaluate-first wave.
- Exact Chinese help/summary wording (must stay honest and match engine).

### Auto-selection log
```
[--auto] Selected all gray areas: Studio body tier & rows, Chinese help/summary, Try-match sample shape, Evaluate BodySnapshot parity, Live-send honesty, FILENAME_CONTAINS scope.
[auto] Studio — Q: How expose multipart rules? → Selected: "Third bodyTier multipart + Query/Header compact rows; ops = Phase 23 lock" (recommended — FEATURES Studio + MatchingRuleFields pattern)
[auto] Help — Q: Op help source? → Selected: "MULTIPART_FIELD_OP_HELP from engine; rewrite body-tab multipart section" (recommended — Phase 13/14 pattern)
[auto] Sample — Q: Field builder vs raw paste? → Selected: "Structured Sample.parts + UI field builder; no mime4j / raw MIME parse" (recommended — STACK + FEATURES anti-raw)
[auto] Evaluate — Q: Parity wire? → Selected: "TryMatchService builds parts-aware BodySnapshot; BodyMatcher only" (recommended — TRY-01 + Phase 23 D-03)
[auto] Live send — Q: Multipart live? → Selected: "Real multipart client when parts present; never fake string body; evaluate is hard gate" (recommended — honesty)
[auto] FILENAME_CONTAINS — Q: Ship in 24? → Selected: "Keep deferred; UI 1:1 with Phase 23 ops" (recommended — scope control)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.4 Multipart Matching + Log Near-Miss; MATCH-F04 field-name only
- `.planning/REQUIREMENTS.md` — MPART-01, MPART-06, TRY-01 (this phase); LOGN-* Phase 25
- `.planning/ROADMAP.md` — Phase 24 goal + three success criteria; UI hint: yes
- `.planning/STATE.md` — engine → Studio → log near-miss order

### Research (v2.4)
- `.planning/research/SUMMARY.md` — phase order 23→24→25; Studio + try-match after engine
- `.planning/research/ARCHITECTURE.md` — TryMatchService MOD for multipart samples; NearMissSection extract is Phase 25
- `.planning/research/FEATURES.md` — Studio compact rows; try-match field editor “later” → structured parts is the Phase 24 MVP; raw paste not preferred
- `.planning/research/PITFALLS.md` — document try-match synthetic construction separately from servlet; never CONTAINS on raw multipart text
- `.planning/research/STACK.md` — zero new deps; mime4j only if Parts blocked (not for try-match paste)

### Prior phase context
- `.planning/phases/23-multipart-engine-model/23-CONTEXT.md` — engine ops frozen; Studio/try-match deferred here; BodySnapshot.MultipartPartView shape
- `.planning/milestones/v2.1-phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — BodyRule additive; op matrix → help
- `.planning/milestones/v2.1-phases/14-matching-studio-json-assert/14-CONTEXT.md` — Studio tier/help patterns to mirror
- `.planning/milestones/v2.3-phases/21-panel-near-miss/21-CONTEXT.md` — try-match near-miss DTO (reuse, don’t re-extract)

### Code (integration points)
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — bodyTier / toBodyRule / fromBodyRule
- `mock-board-ui/src/matching/matchingHelp.ts` — stale multipart “unsupported” copy
- `mock-board-ui/src/components/TryMatchPanel.tsx` — sample form → evaluate/live
- `src/main/java/com/mockboard/admin/dto/TryMatchRequest.java` — Sample currently string body only
- `src/main/java/com/mockboard/admin/TryMatchService.java` — `toBodySnapshot` string-only (must become parts-aware)
- `src/main/java/com/mockboard/admin/TryMatchLiveSender.java` — string `spec.body` today
- `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` — `BodySnapshot` + `MultipartPartView`
- `src/main/java/com/mockboard/engine/matching/MultipartFieldOp.java` — PRESENT|EQUALS|CONTAINS|FILENAME_EQUALS
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — match + Chinese diagnose
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — op matrix / help source of truth
- `.cursor/rules/automated-testing.mdc` — Vitest + backend tests required with UI/behavior

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MatchingRuleFields` bodyTier + assert Form.List patterns — add `multipart` tier similarly
- `JSON_ASSERT_OP_HELP` / `optionsFromHelp` — clone for multipart ops
- `AttributionBuilder` multipart summary wording — align Studio summaries with admin attribution style
- `BodySnapshot.MultipartPartView` — canonical part shape for evaluate samples
- `BodyMatcher` + diagnose — already handles `MULTIPART_FIELDS` (Phase 23); try-match only needs correct snapshot
- Existing TryMatchPanel near-miss rendering — keep as-is; multipart diagnose should flow through failed body details

### Established Patterns
- Body tier exclusivity (whole vs path_assert vs now multipart)
- Help text driven by frozen engine op matrix
- Additive DTO fields (schemaVersion 1 / Sample.parts optional)
- Soft miss + Chinese diagnose — UI displays; does not invent match logic
- Vitest mapper tests for MatchingRuleFields (JSON_ASSERT precedent)

### Integration Points
- Save path: EndpointDrawer → MatchingRuleFields → admin API BodyRule (validator already knows MULTIPART_FIELDS)
- Evaluate: TryMatchPanel → POST try-match → TryMatchService → BranchSelector → BodyMatcher
- Live: TryMatchPanel → try-match/live → TryMatchLiveSender (must stay honest for multipart)

</code_context>

<specifics>
## Specific Ideas

- FEATURES “try-match field editor (not raw paste)” listed as post-MVP convenience — Phase 24 still ships a **minimal** structured parts builder because TRY-01 cannot be met with string-only Sample + current `toBodySnapshot`.
- Phase 23 help freeze: UI must not invent ops the engine does not implement.
- Snapshot / CallLogs near-miss honesty remains Phase 25 — do not expand CallLogsPage here.

</specifics>

<deferred>
## Deferred Ideas

- Call-log isomorphic near-miss + honesty Alerts → Phase 25 (LOGN-01..03)
- Extract shared `NearMissSection` → Phase 25
- FILENAME_CONTAINS / richer file matchers → Future
- Raw MIME paste reconstruction / mime4j → only if structured parts proven insufficient
- Per-part Content-Type matchers → Future
- Binary/size-class file matchers → Future

</deferred>

---

*Phase: 24-Matching Studio + Try-match Multipart*
*Context gathered: 2026-08-10*
