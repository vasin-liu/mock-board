# Phase 13: JSON_ASSERT Engine + Admin API - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-29
**Phase:** 13-JSON_ASSERT Engine + Admin API
**Mode:** `--auto`
**Areas discussed:** Wire shape & domain model, Operator semantics, EQ typing, Runtime soft failure, ProblemDetail validation shape, Attribution

---

## Wire shape & domain model

| Option | Description | Selected |
|--------|-------------|----------|
| Extend BodyRule with asserts[] (recommended) | Additive 4th field; JSON_ASSERT uses asserts; legacy JSON_PATH keeps value | ✓ |
| Separate BodyAssertRule type replacing BodyRule | Parallel type union — more migration surface | |
| Encode asserts inside BodyRule.value as JSON string | Avoids record change; fragile / opaque | |

**User's choice:** [auto] Extend BodyRule with asserts[] (recommended default)
**Notes:** Matches design §Wire shape and plan Task 1.

---

## Operator semantics

| Option | Description | Selected |
|--------|-------------|----------|
| Design matrix as written (recommended) | EXISTS≠NOT_EMPTY; EMPTY only ""/[]/{}; REGEX=find; AND rows | ✓ |
| Treat EMPTY like legacy JSON_PATH inverse | Would collapse EXISTS/EMPTY distinctions | |
| REGEX full matches() | Stricter than design; breaks partial intent | |

**User's choice:** [auto] Design matrix as written (recommended default)
**Notes:** BodyMatcherTest becomes Phase 14 help source of truth.

---

## EQ typing

| Option | Description | Selected |
|--------|-------------|----------|
| JSON text fragment + JsonNode.equals (recommended) | `"42"` ≠ `42`; invalid JSON rejected on save | ✓ |
| Always string-compare stringify(actual) | Loses typed equality; simpler UX but weaker | |
| Coerce numbers/strings loosely | Surprising hits; hard to document | |

**User's choice:** [auto] JSON text fragment + JsonNode.equals (recommended default)
**Notes:** STATE called this out as a discuss lock item.

---

## Runtime soft failure

| Option | Description | Selected |
|--------|-------------|----------|
| Soft miss, no 500 (recommended) | Same as existing JSON_* parse/path failures | ✓ |
| 500 on bad path at runtime | Violates ASSERT-03 | |
| Hard fail only for REGEX compile | Inconsistent with other ops | |

**User's choice:** [auto] Soft miss, no 500 (recommended default)

---

## ProblemDetail validation shape

| Option | Description | Selected |
|--------|-------------|----------|
| errors[] {path,message} with assert index (recommended) | Mirror ImportValidationException; e.g. responses[i].bodyRule.asserts[j].op | ✓ |
| Single detail string with index in prose | Harder for UI field binding | |
| Bean Validation only (@Valid on nested) | May miss cross-field op/value rules | |

**User's choice:** [auto] errors[] with assert index pointers (recommended default)
**Notes:** STATE called ProblemDetail pointer shape out as a discuss lock item. Prefer code ASSERT_VALIDATION.

---

## Attribution

| Option | Description | Selected |
|--------|-------------|----------|
| Summary string path+op AND join (recommended) | `body json_assert $.items EMPTY && $.id EQ` | ✓ |
| Full miss-index telemetry required | Design: best-effort, not blocker | |
| No attribution change | Logs stay opaque | |

**User's choice:** [auto] Summary string path+op AND join (recommended default)

---

## Claude's Discretion

- Exception type naming / whether to reuse ImportValidationException
- Jayway Option defaults for null handling
- Ignoring vs rejecting stray `value` on JSON_ASSERT

## Deferred Ideas

- UI / help / convert → Phase 14
- Query/Header polish → Phase 15
- IMEX docs + suite closeout → Phase 16
