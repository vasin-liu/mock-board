# Phase 19: OR assert groups - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-03
**Phase:** 19-OR assert groups
**Mode:** `--auto`
**Areas discussed:** Wire shape & precedence, Validator caps & ProblemDetail, Engine OR evaluation, Attribution narrative, MatchingRuleFields UI/help, IMEX fail-loud story

---

## Wire shape & precedence

| Option | Description | Selected |
|--------|-------------|----------|
| Additive `List<List<BodyAssert>> assertGroups`; groups win; single→flat asserts; multi→groups only; never flatten OR | Research Pattern 2 + silent-AND safety | ✓ |
| Always emit assertGroups even for one group | Simpler UI mapper; worse v2.1 wire identity | |
| Nested `{ asserts: [...] }` group objects | Clearer named paths; extra domain type | |
| Dual-write flattened asserts alongside groups | Older servers would AND OR groups silently | |

**User's choice:** [auto] Additive List\<List\<BodyAssert\>\> with single-group flat save / multi-group assertGroups-only
**Notes:** Never flatten OR into asserts — silent semantic change on pre-OR runtimes.

---

## Validator caps & ProblemDetail

| Option | Description | Selected |
|--------|-------------|----------|
| 8 groups / 32 total asserts; reject empty; pointers into assertGroups[g][i] | Align research + existing MAX_ASSERTS | ✓ |
| Raise total cap above 32 | More headroom; more validation drift | |
| Allow empty groups as soft-miss only | Weaker save-time invariants | |

**User's choice:** [auto] 8 / 32 + fail-loud empty groups + indexed ProblemDetail paths
**Notes:** Flat asserts[i] pointers remain for single-group saves.

---

## Engine OR evaluation

| Option | Description | Selected |
|--------|-------------|----------|
| Short-circuit OR L→R; AND within; soft-miss per group; ops unchanged; Q/H stay AND | MATCH-F03 one-level groups | ✓ |
| Evaluate all groups (no short-circuit) | Richer miss debug; slower; not required | |
| Full boolean AST | MATCH-F07 Future | |

**User's choice:** [auto] Short-circuit OR-of-AND; no AST
**Notes:** Scope creep to AST redirected to MATCH-F07.

---

## Attribution narrative

| Option | Description | Selected |
|--------|-------------|----------|
| `&&` within / `||` between; Q/H unchanged; reuse AttributionBuilder | OR-04 + Phase 18 D-06 | ✓ |
| Only show winning group index | Less config transparency | |
| New React-side OR explanation builder | Dual narrative drift risk | |

**User's choice:** [auto] AttributionBuilder OR summary string; shared with try-match
**Notes:** No AttributionPayload schema break.

---

## MatchingRuleFields UI/help

| Option | Description | Selected |
|--------|-------------|----------|
| Nested Form.List groups; 组内且、组间或; wrap flat on load; update help/summaries | OR-03 | ✓ |
| Toggle “OR mode” without visible groups | Pitfall: hides semantics | |
| Rewrite MatchingRuleFields mappers from scratch | Unnecessary churn after Phase 17 compose | |

**User's choice:** [auto] Nested group chrome + help rewrite; compose existing mappers
**Notes:** Query/Header remain AND.

---

## IMEX fail-loud story

| Option | Description | Selected |
|--------|-------------|----------|
| schemaVersion 1 + round-trip IT + docs operator contract; this runtime fail-loud invalid groups; no OAS drafts | OR-05 + COMPAT pattern | ✓ |
| Bump schemaVersion for assertGroups | Breaks additive v2.1 story | |
| Rely on silent strip only with no docs | Violates OR-05 | |

**User's choice:** [auto] schemaVersion 1 + docs + round-trip coverage; no OAS JSON_ASSERT drafts
**Notes:** Document pre-OR import hazard when Jackson ignores unknown fields.

---

## Claude's Discretion

- Exact Chinese microcopy for add-group CTA / group titles
- Thin AssertGroup type vs raw List\<List\>
- Extra try-match Vitest OR fixture if cheap
- Exact cap error message wording

## Deferred Ideas

- MATCH-F07 full boolean AST
- Query/Header OR
- MATCH-F04 / F05 / F06
- schemaVersion bump for stricter cross-version enforcement
