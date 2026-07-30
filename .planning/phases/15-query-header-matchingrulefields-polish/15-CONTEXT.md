# Phase 15: Query/Header MatchingRuleFields Polish - Context

**Gathered:** 2026-07-30
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from design + Phase 14 patterns)

<domain>
## Phase Boundary

Deliver **Query/Header MatchingRuleFields polish** so users edit match rules as compact name | type | value rows (value hidden for PRESENT/ABSENT), can quick-add exact / present / regex presets, and see a stable Chinese per-row summary—**without changing matcher semantics**, wire types, or engine behavior.

**In scope:** QH-01, QH-02, QH-03 — UI-only changes inside `RuleListFields` / `QueryRuleList` / `HeaderRuleList`, extend `matchSummaries.ts` for Q/H summaries, Vitest + RTL for interactive behavior (quick-add, value visibility, summaries).

**Out of scope:** Matcher/engine/API semantic changes; help copy ownership or Collapse chrome (Phase 14 HELP-* already shipped — do not reopen); Body assert editor (Phase 14); IMEX / full suite closeout (COMPAT → Phase 16); new match types beyond EXACT/REGEX/PRESENT/ABSENT.

</domain>

<decisions>
## Implementation Decisions

### Compact row layout (QH-01)
- **D-01:** Keep the existing **single Flex row** of name | type | value | delete (same Form.List field model). Make it **compact** by dropping per-field `label` text on the row (use Input/Select **placeholders** instead: 参数名 / Header 名, 匹配方式, 期望值/正则表达式) so the row is one visual line; tighten Flex `gap` and delete-button vertical align to inputs (no `marginTop: 30` for label offset). Do **not** switch to a Table or multi-line card per rule.
- **D-02:** Section-level helper + empty-state copy stay (AND semantics, Query/Header empty meaning). Empty-state strings may be updated only to mention quick-add (e.g. still「未添加 … 条件」plus guidance to use shortcuts or「添加条件」)—do not remove empty-state.

### Value visibility PRESENT / ABSENT (QH-01)
- **D-03:** Keep `needsValueField` — value Input **shown only** for `EXACT` | `REGEX`; **hidden** for `PRESENT` | `ABSENT`. On type change to PRESENT/ABSENT, **clear** the row’s stored `value` in form state (mirror Phase 14 Body D-04). `buildQueryRules` / `buildHeaderRules` already omit value for those types on save — preserve that; do not change engine meaning of PRESENT/ABSENT.
- **D-04:** Client required rule on value when the field is visible (EXACT/REGEX); name remains required. No new match types.

### Quick-add shortcuts (QH-02)
- **D-05:** Provide **three** quick-add controls for both Query and Header lists: **「精确」** → `{ type: 'EXACT' }`, **「存在」** → `{ type: 'PRESENT' }`, **「正则」** → `{ type: 'REGEX' }`. **No** dedicated ABSENT quick-add (ABSENT remains available via type Select only)—matches design “exact / present / regex”.
- **D-06:** Keep the existing dashed **「添加条件」** button as a fourth path; it continues to add a default row (`type` initialValue `EXACT`, same as today). Place quick-add as a compact button group **above or immediately beside**「添加条件」(planner picks Ant Design `Space`/`Flex` layout); all disabled when the list/`MatchingRuleFields` is disabled.

### Chinese per-row summaries (QH-03)
- **D-07:** Stable summary line **under each row** (muted `Typography.Text` / secondary), not an aggregate footer. Format locked:
  - Query: `query.{name} {verb}[…]`
  - Header: `header.{name} {verb}[…]`
  - Verbs: `EXACT` → `精确 = "{preview}"`; `REGEX` → `正则 {pattern}` (pattern truncated, no extra `=` unless empty); `PRESENT` → `存在`; `ABSENT` → `不存在`
  - Design exemplar: `query.id 精确 = "42"`
  - Blank / incomplete name → muted placeholder `（请填写名称）` (do not crash)
  - Value preview truncation: reuse `truncatePreview` from `matchSummaries.ts` (same 24-char default as Body)
- **D-08:** Implement `summarizeQueryRule` / `summarizeHeaderRule` (or one parameterized helper) in **`mock-board-ui/src/matching/matchSummaries.ts`** — pure functions, Vitest-covered. Do **not** put summary strings in `matchingHelp.ts`. Do **not** reopen help Collapse / tooltip ownership (Phase 14 D-10/D-11).

### Testing & non-goals
- **D-09:** Vitest + RTL in `MatchingRuleFields.test.tsx` (extend existing): (1) quick-add exact/present inserts typed rows; (2) PRESENT hides value (and clears when switching type); (3) summary text appears for a filled EXACT row in the locked Chinese format. No Playwright required for this phase unless already wired elsewhere.
- **D-10:** **No matcher semantic / API / mapper wire-shape changes.** `QueryMatchType` / `HeaderMatchType`, `buildQueryRules` / `buildHeaderRules` behavior stay; polish is presentation + form UX only.

### Claude's Discretion
- Exact Ant Design control for quick-add (small `Button` vs `Segmented` vs link buttons).
- Whether quick-add sits on the same row as「添加条件」or a row above it.
- Whether REGEX summary uses bare pattern (`正则 ^A`) or lightly quoted — prefer bare pattern to mirror Body D-06 REGEX style; EXACT always uses `精确 = "…"`.
- Whether placeholder-only compact rows need a one-time column legend above the list — optional; prefer placeholders only if space is clear.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / design (QH UX)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — § Query / Header UX: compact rows, quick-add exact/present/regex, Chinese summary example `query.id 精确 = "42"`
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — Task 7: Query/Header row polish (Vitest → compact + quick-add + summaries)

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — QH-01, QH-02, QH-03
- `.planning/ROADMAP.md` — Phase 15 goal + success criteria
- `.planning/PROJECT.md` — v2.1 milestone framing

### Prior phase (patterns locked — honor, do not reopen)
- `.planning/phases/14-body-assert-ui-in-editor-help/14-CONTEXT.md` — D-04 value hide/clear pattern; D-06/D-07 summary module + verbs; D-10/D-11 MatchingRulesHelp + `matchingHelp.ts` ownership (already on Q/H tabs)
- `mock-board-ui/src/matching/matchSummaries.ts` — extend for Q/H; keep Body assert helpers
- `mock-board-ui/src/matching/matchingHelp.ts` — Q/H type help already present; do not relocate copy

### Integration points
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — `RuleListFields`, `QueryRuleList`, `HeaderRuleList`, `needsValueField`, `buildQueryRules` / `buildHeaderRules`
- `mock-board-ui/src/components/MatchingRuleFields.test.tsx` — extend for QH behaviors

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `RuleListFields` — already name | type | value Flex Form.List; `needsValueField` hides value for PRESENT/ABSENT (QH-01 partially done — needs compact + clear-on-type-change + summary)
- `matchSummaries.ts` — `truncatePreview`, Body `summarizeBodyAssert`; add Q/H summarizers here
- `QUERY_TYPE_OPTIONS` / `HEADER_TYPE_OPTIONS` + `helpOptionRender` — type Select + tooltips stay; quick-add only presets type
- `MatchingRulesHelp` on Query/Header tabs — already shipped; leave alone

### Established Patterns
- Ant Design Form.List + Flex rows + type-driven conditional value field
- Chinese labels via `matchingHelp` `shortLabel` (精确值 / 正则 / 存在 / 不存在)
- Vitest + RTL for MatchingRuleFields interactive behavior
- Body assert: hide+clear value on op change; summary under row — mirror for Q/H

### Integration Points
- Form paths: `responses[i].queryRules` / `headerRules` rows `{ name, type, value }`
- Save: existing `buildQueryRules` / `buildHeaderRules` strip value when `!needsValueField`
- No EndpointDrawer API contract change expected

</code_context>

<specifics>
## Specific Ideas

- Design/plan exemplar summary: `query.id 精确 = "42"` — Vitest should assert this shape (or Header equivalent `header.Authorization …`).
- Quick-add set is exactly three: exact / present / regex — not ABSENT.
- Phase 14 already deferred QH compact/quick-add into this phase; help Collapse on Q/H is **done** — do not rework help chrome here.

</specifics>

<deferred>
## Deferred Ideas

- IMEX schemaVersion docs / older-runtime fail-clearly + full automated suite green → Phase 16 (COMPAT-*)
- ABSENT quick-add shortcut — not in design; users use type Select
- Try-match / dry-run panel → explicit non-goal
- First-visit auto-expand of「匹配规则说明」→ nice-to-have, not this phase

</deferred>

---

*Phase: 15-Query/Header MatchingRuleFields Polish*
*Context gathered: 2026-07-30*
*Auto-mode: all gray areas resolved with recommended defaults*
