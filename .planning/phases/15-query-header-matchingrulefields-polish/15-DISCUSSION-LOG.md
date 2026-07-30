# Phase 15: Query/Header MatchingRuleFields Polish - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-30
**Phase:** 15-Query/Header MatchingRuleFields Polish
**Mode:** `--auto`
**Areas discussed:** Compact row layout, Value visibility PRESENT/ABSENT, Quick-add shortcuts, Chinese per-row summary format

---

## [--auto] Area selection

`[--auto] Selected all gray areas: Compact row layout, Value visibility PRESENT/ABSENT, Quick-add shortcuts, Chinese per-row summary format.`

No AskUserQuestion — recommended/first options chosen in a single pass.

---

## Compact row layout

| Option | Description | Selected |
|--------|-------------|----------|
| Compact Flex, placeholder-only fields (recommended) | Keep name\|type\|value\|delete Flex; drop row labels; tighten gap/align | ✓ |
| Keep labeled Form.Items, only shrink gaps | Current chrome, minor spacing tweak | |
| Ant Design Table columns | Heavier redesign | |

**User's choice:** [auto] Compact Flex, placeholder-only fields (recommended default)
**Notes:** `[auto] Compact row layout — Q: "How compact should Query/Header rows be?" → Selected: "Compact Flex, placeholder-only fields" (recommended default)`. Empty-state + AND helper retained (D-02).

---

## Value visibility PRESENT/ABSENT

| Option | Description | Selected |
|--------|-------------|----------|
| Hide + clear value on type change (recommended) | Mirror Body D-04; needsValueField unchanged | ✓ |
| Hide only; leave stale value in form | build*Rules already strips on save | |
| Always show value; disable for PRESENT/ABSENT | Worse denseness | |

**User's choice:** [auto] Hide + clear value on type change (recommended default)
**Notes:** `[auto] Value visibility — Q: "What happens to value when type is PRESENT/ABSENT?" → Selected: "Hide + clear value on type change" (recommended default)`. No matcher semantic change (D-10).

---

## Quick-add shortcuts

| Option | Description | Selected |
|--------|-------------|----------|
| Three shortcuts: 精确 / 存在 / 正则 + keep「添加条件」(recommended) | Matches design exact/present/regex; ABSENT via Select | ✓ |
| Four shortcuts including ABSENT | Extra vs design | |
| Replace「添加条件」with shortcuts only | Removes generic add path | |

**User's choice:** [auto] Three shortcuts + keep「添加条件」(recommended default)
**Notes:** `[auto] Quick-add — Q: "Which quick-add presets?" → Selected: "精确 / 存在 / 正则 + keep 添加条件" (recommended default)`.

---

## Chinese per-row summary format

| Option | Description | Selected |
|--------|-------------|----------|
| `query.`/`header.` prefix + locked verbs under each row (recommended) | Exemplar `query.id 精确 = "42"`; REGEX bare pattern; blank → （请填写名称） | ✓ |
| Chinese scope prefix (参数./头.) | Differs from design exemplar | |
| Aggregate footer summaries only | Weaker per-row feedback | |

**User's choice:** [auto] `query.`/`header.` prefix + locked verbs under each row (recommended default)
**Notes:** `[auto] Chinese summary — Q: "What per-row summary format?" → Selected: "query./header. prefix + locked verbs under each row" (recommended default)`. Ownership: `matchSummaries.ts` (D-08); help module untouched.

---

## Claude's Discretion

- Quick-add Ant Design control variant and exact placement relative to「添加条件」
- Optional column legend vs placeholders-only
- REGEX summary quoting nuance (prefer bare pattern)

## Deferred Ideas

- ABSENT quick-add — not in design
- Phase 16 COMPAT / IMEX closeout
- Try-match panel; first-visit help auto-expand
