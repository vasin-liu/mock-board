# Phase 17: Matching Studio Drawer IA - Context

**Gathered:** 2026-07-30
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.2 research + milestone locks)

<domain>
## Phase Boundary

Deliver **Matching Studio EndpointDrawer information architecture**: reorganize the long-scroll branch editor into scannable **Matching / Responses / Faults** sections, keep endpoint identity visible, preserve v2.1 MatchingRuleFields behavior (Vitest green), and ship a **Try-match panel shell** (layout + placeholder only — dry-run API wiring is Phase 18).

**In scope:** STUDIO-01, STUDIO-02, STUDIO-03 — UI/layout only inside `EndpointDrawer` (+ thin presentational shell component for try-match). Relocate/compose existing MatchingRuleFields; keep form mappers/wire shapes.

**Out of scope:** Try-match evaluate API / paste/log seed behavior (TRY-* → Phase 18); OR assert groups (OR-* → Phase 19); multipart; live mock send; matcher/engine changes; rewriting `buildQueryRules` / `buildHeaderRules` / body assert mappers.

</domain>

<decisions>
## Implementation Decisions

### Primary navigation chrome (STUDIO-01)
- **D-01:** Use **Ant Design `Tabs`** as the primary section chrome for the selected branch: **匹配 (Matching) | 响应 (Responses) | 故障 (Faults) | 试匹配 (Try-match)**. Do **not** keep Matching + Response + Fault as one continuous vertical scroll. Tabs must switch content without remounting the whole Form (preserve dirty branch form state).
- **D-02:** Keep the existing **branch list** (create/select/reorder/copy/delete) as a persistent rail **above or beside** the tabs (reuse `selectedBranchIndex` pattern). Switching tabs does not change the selected branch; switching branch resets tab content to that branch’s fields (same Form.List indexing as today).

### Identity chrome (STUDIO-01 success #4)
- **D-03:** Keep **method + path** visible while editing: sticky/persistent header region under the Drawer title (or enhanced `drawerTitle`) showing live form `method` + `path`. Do not hide identity behind a collapsed “基本信息” only. Priority / enabled / pathType may remain in a compact “接口” strip above tabs — planner may Collapse secondary fields, but method/path stay visible.

### Matching / Responses / Faults content split
- **D-04:** **Matching tab** = Query/Header/Body matching only — host existing `MatchingRuleFields` (v2.1 polish intact). **Responses tab** = statusCode, contentType, response headers, responseBodyMode, body editors (static/template/script). **Faults tab** = faultMode, delayMs, timeoutStyle, malformedPreset (+ existing fault helper copy). Do not duplicate MatchingRuleFields into Responses.
- **D-05:** Preserve current fault vs response interaction copy (e.g. extended fault overrides status/body warnings) on the Faults and/or Responses tabs as applicable — do not silently drop those Alerts.

### MatchingRuleFields preservation (STUDIO-02)
- **D-06:** **Relocate/compose — do not rewrite** MatchingRuleFields mappers or matchSummaries/matchingHelp ownership. EndpointDrawer continues to import `MatchingRuleFields` + existing builders. Phase 17 Vitest must keep existing MatchingRuleFields suites green; add EndpointDrawer layout tests for tab presence / shell, not a full MatchingRuleFields rewrite.
- **D-07:** No matcher semantic / API / wire-shape changes in this phase.

### Try-match panel shell (STUDIO-03)
- **D-08:** Fourth tab **「试匹配」** is the dedicated shell location (not a footer under Matching). Phase 17 ships a **non-functional shell**: title/label **试匹配（不发真实请求）**, short placeholder explaining Phase 18 will add paste / log-seed / run, disabled primary action or “即将提供” empty state. **No** admin try-match API calls in Phase 17.
- **D-09:** Do **not** implement paste editors, log picker, or result attribution panel beyond static placeholder chrome — those are Phase 18 (TRY-01..05). Shell may reserve vertical space / `data-testid="try-match-panel"` for Phase 18 wiring.

### Testing & non-goals
- **D-10:** Vitest + RTL on EndpointDrawer: (1) tabs Matching/Responses/Faults/试匹配 exist; (2) MatchingRuleFields still mounts under Matching; (3) try-match shell testid/placeholder visible; (4) method/path remain visible with form values. Prefer `--maxWorkers=1 --pool=threads` host pattern from prior phases. No Playwright required for Phase 17 unless already trivial.
- **D-11:** Scope creep redirected: live send, OR groups, log snapshot storage, boolean AST → Future / later phases.

### Claude's Discretion
- Exact left-rail vs top branch-list Flex proportions; Drawer `width` / responsive stack (`isStacked` already exists — keep usable on narrow).
- Whether “接口” basics (priority, description) sit in a Collapse above tabs or a fifth non-branch tab — prefer compact strip above tabs to avoid burying Matching.
- Placeholder illustration vs plain Empty for try-match shell.
- Whether default active tab is Matching on open (recommended: yes).

### Auto-selection log
```
[--auto] Selected all gray areas: Primary navigation chrome, Identity chrome, Section content split, MatchingRuleFields preservation, Try-match shell placement.
[auto] Navigation — Q: Tabs vs Collapse vs split? → Selected: "Ant Design Tabs Matching|Responses|Faults|试匹配" (recommended)
[auto] Branch list — Q: Where? → Selected: "Persistent rail with selectedBranchIndex" (recommended)
[auto] Identity — Q: How keep method/path visible? → Selected: "Sticky/persistent header strip" (recommended)
[auto] Try-match shell — Q: Tab vs footer? → Selected: "Dedicated 试匹配 tab + placeholder only" (recommended)
[auto] MatchingRuleFields — Q: Rewrite vs relocate? → Selected: "Relocate/compose; keep Vitest green" (recommended)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.2 Matching Studio goal; delivery order IA → try-match → OR
- `.planning/REQUIREMENTS.md` — STUDIO-01, STUDIO-02, STUDIO-03
- `.planning/ROADMAP.md` — Phase 17 success criteria
- `.planning/research/SUMMARY.md` — W1 Drawer IA implications; zero new deps; MatchingRuleFields regression pitfall
- `.planning/research/ARCHITECTURE.md` — EndpointDrawer + TryMatchPanel shell; Phase 17 before dry-run API
- `.planning/research/PITFALLS.md` — Drawer IA regresses MatchingRuleFields; dual-matcher fork (defer API to 18)

### Prior phase context (patterns to preserve)
- `.planning/milestones/v2.1-phases/14-body-assert-ui-in-editor-help/14-CONTEXT.md` — MatchingRuleFields / help ownership
- `.planning/milestones/v2.1-phases/15-query-header-matchingrulefields-polish/15-CONTEXT.md` — Q/H polish; no mapper rewrites

### Code (current long-scroll drawer)
- `mock-board-ui/src/components/EndpointDrawer.tsx` — Form + branch list + MatchingRuleFields + response/fault fields
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — must keep working under Matching tab
- `mock-board-ui/src/components/EndpointDrawer.test.tsx` — extend for IA / shell; keep JSON_ASSERT edit cases

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- `EndpointDrawer` already has `selectedBranchIndex`, branch list UI, Form.List `responses`, `MatchingRuleFields` import, fault Alerts, `isStacked` responsive flag, drawer title with method/path
- MatchingRuleFields + matchSummaries + matchingHelp are v2.1-complete — compose only

### Established patterns
- Ant Design Form + Drawer; Vitest RTL with maxWorkers=1 threads
- Chinese UI copy; testids for interactive regions

### Integration points
- Phase 18 will wire Try-match tab content to admin dry-run API — shell must expose stable testid/mount point
- Do not touch Java engine/admin APIs in Phase 17

</code_context>

<specifics>
## Specific Ideas to Capture

- Tab labels: **匹配 / 响应 / 故障 / 试匹配**
- Try-match shell must include the phrase **试匹配（不发真实请求）** so Phase 18 does not rebrand
- Default open tab: **匹配**

</specifics>

<deferred>
## Deferred Ideas

- Full try-match paste/log/run + attribution → Phase 18
- OR assert group UI → Phase 19
- Optional call-log request snapshot for one-click full replay → TRY-F01 Future
- Panel live「真发」→ MATCH-F06 Future
- Near-miss ranking / boolean AST → Future

</deferred>
