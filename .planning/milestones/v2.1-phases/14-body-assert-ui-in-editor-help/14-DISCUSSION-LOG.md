# Phase 14: Body Assert UI + In-Editor Help - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-29
**Phase:** 14-Body Assert UI + In-Editor Help
**Mode:** `--auto` (single pass; recommended/first option each question; no AskUserQuestion)
**Areas discussed:** Body mode switch, Assert value visibility & defaults, Chinese summary format, Legacy JSON_PATH convert UX, Help panel placement, Tooltip copy ownership & QH help scope

---

## Body mode switch (Whole body vs Path asserts)

| Option | Description | Selected |
|--------|-------------|----------|
| Two-tier Segmented/Radio「整段 Body」\|「路径断言」then type Select or assert list | Matches design top-level body mode; avoids conflating JSON_ASSERT with whole-body types | ✓ |
| Flat Select: add JSON_ASSERT alongside JSON_EQUAL/… | Minimal change to current BodyRuleFields | |
| Tabs inside Body for Whole vs Path | Extra chrome; duplicates MatchingRuleFields Tabs | |

**User's choice:** [auto] Two-tier Segmented/Radio「整段 Body」|「路径断言」
**Notes:** `[auto] Body mode switch — Q: "How should Whole body vs Path asserts be presented?" → Selected: "Two-tier Segmented/Radio" (recommended default from design). Switching tiers clears the other tier's form fields (D-02).`

---

## Assert value visibility & new-row defaults

| Option | Description | Selected |
|--------|-------------|----------|
| Show value only for EQ/CONTAINS/REGEX; clear on hide; default new op=EXISTS | Aligns BODY-01 + Phase 13 value-required ops; EXISTS is safest first assert | ✓ |
| Always show value field (optional) | Simpler Form but invites invalid empty values for EXISTS/EMPTY | |
| Default new op=NOT_EMPTY | Matches convert default; less intuitive for greenfield asserts | |

**User's choice:** [auto] Value visibility + clear; default EXISTS
**Notes:** `[auto] Assert rows — Q: "When show value / default op?" → Selected: "EQ|CONTAINS|REGEX only; clear when hidden; default EXISTS" (recommended). EQ uses plain Input + JSON-fragment helper (not Monaco).`

---

## Chinese summary format

| Option | Description | Selected |
|--------|-------------|----------|
| `{path} {中文动词}[ value]` with locked verb map (存在/不存在/为空/非空/等于/包含/正则) in matchSummaries.ts | Stable, plan examples (`$.items 为空`); Vitest-friendly | ✓ |
| Full sentence summaries (「路径 $.items 必须为空数组或空对象」) | Verbose; harder to scan in dense Form.List | |
| English op enum in summary (`$.items EMPTY`) | Conflicts with BODY-02 Chinese requirement | |

**User's choice:** [auto] Compact path + Chinese verb + optional value preview
**Notes:** `[auto] Summaries — Q: "Chinese summary format?" → Selected: "path + locked 中文动词" (recommended from plan examples).`

---

## Legacy JSON_PATH convert UX

| Option | Description | Selected |
|--------|-------------|----------|
| Alert「(旧) 路径非空」+ button「转换为路径断言」→ single NOT_EMPTY; no auto-convert; keep JSON_PATH in Whole-body options as (旧) | Design + BODY-03; closest legacy semantics | ✓ |
| Auto-convert on load to JSON_ASSERT | Silent rewrite surprises; Phase 13 forbids mandatory migration | |
| Convert to EXISTS instead of NOT_EMPTY | Diverges from design/plan closest-behavior choice | |
| Hide JSON_PATH from Select entirely (load-only) | Harder for power users to re-edit without convert | |

**User's choice:** [auto] Optional Alert+convert → NOT_EMPTY; keep labeled legacy option
**Notes:** `[auto] Legacy convert — Q: "Convert UX?" → Selected: "Alert + optional convert to NOT_EMPTY; keep (旧) option" (recommended).`

---

## Help panel placement

| Option | Description | Selected |
|--------|-------------|----------|
| Per-tab Collapse「匹配规则说明」, collapsed by default, ScriptApiCheatSheet-style | HELP-01 exact; proven pattern in codebase | ✓ |
| Single drawer-level help for all match dimensions | Harder to keep tab-relevant; design says per Tab | |
| Always-expanded help Paragraph | Noisy; fails collapsed-by-default criterion | |
| First-visit localStorage auto-expand | Design nice-to-have; skip for v1 | |

**User's choice:** [auto] Per-tab Collapse, collapsed by default
**Notes:** `[auto] Help panel — Q: "Where/how show 匹配规则说明?" → Selected: "Per-tab Collapse, collapsed default" (recommended).`

---

## Tooltip copy ownership & QH help scope

| Option | Description | Selected |
|--------|-------------|----------|
| matchingHelp.ts owns all copy; tooltips on ops + QH types; BodyMatcherTest = behavior SoT; ship HELP for QH types now (compact polish stays Phase 15) | Design + HELP-02; unblocks Phase 15 reuse | ✓ |
| Inline strings scattered in MatchingRuleFields JSX | Drift risk vs engine matrix | |
| Defer all Query/Header tooltips to Phase 15 | Would leave HELP-01/02 incomplete for those tabs | |
| Generate help from Java enums via shared codegen | Out of scope; overkill for v2.1 | |

**User's choice:** [auto] matchingHelp.ts + QH tooltips in Phase 14
**Notes:** `[auto] Tooltip ownership — Q: "Who owns help copy / QH scope?" → Selected: "matchingHelp.ts; include QH type tooltips now" (recommended). Enum/key sync checklist via Vitest.`

---

## Claude's Discretion

- Segmented vs Radio for top Body switch
- Summary placement under vs beside row
- Alert type info vs warning
- ProblemDetail assert pointer → Form field mapping depth

## Deferred Ideas

- QH compact rows + quick-add → Phase 15
- IMEX/COMPAT closeout → Phase 16
- Try-match panel, OR assert trees, Monaco EQ editor → out of scope / future
