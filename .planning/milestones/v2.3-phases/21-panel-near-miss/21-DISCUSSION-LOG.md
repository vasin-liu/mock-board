# Phase 21: Panel Near-Miss - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-05
**Phase:** 21-Panel Near-Miss
**Mode:** `--auto`
**Areas discussed:** Evaluate trigger scope, Ranking & K budget, Diagnose/Chinese OR copy, Panel UI surface

---

## Evaluate trigger scope

| Option | Description | Selected |
|--------|-------------|----------|
| Always on evaluate (hit+miss) | Cap K; panel-only | ✓ |
| Miss-only | Skip near-miss when there is a hit | |
| Opt-in `includeNearMisses` flag | Client controls cost | |

**User's choice:** [auto] Always on evaluate (hit+miss)
**Notes:** ARCHITECTURE Pattern 2; NEAR-03/04 isolation from dispatch/logs/404.

---

## Ranking & K budget

| Option | Description | Selected |
|--------|-------------|----------|
| Failed-rule distance − ε specificity; K=5 | Diagnostic sort only | ✓ |
| WireMock-style continuous distance in BranchSelector | Semantic fork | |
| Unbounded evaluate-all | CPU risk | |

**User's choice:** [auto] Failed-rule distance; K=5
**Notes:** PITFALLS — never put distance in winner selection.

---

## Diagnose / Chinese OR copy

| Option | Description | Selected |
|--------|-------------|----------|
| Additive diagnose helpers + best OR group + 组内且/组间或 | Structured DTO | ✓ |
| React-only string building | Drift risk | |
| Dump all OR groups always | Noisy | |

**User's choice:** [auto] Additive diagnose + best group + Chinese OR semantics

---

## Panel UI surface

| Option | Description | Selected |
|--------|-------------|----------|
| TryMatchPanel list only | No Call Logs | ✓ |
| Also Call Logs detail | MATCH-F08-LOG | |
| Near-miss as primary CTA chrome | Confuses with live send | |

**User's choice:** [auto] TryMatchPanel list only

---

## Claude's Discretion

- Exact Chinese section titles
- failedBody shape for non-assert body rules
- ε specificity constant
- Optional diagnose warnings[]

## Deferred Ideas

- MATCH-F08-LOG / NEAR-F01 / Phase 22 live send
- includeNearMisses client flag
