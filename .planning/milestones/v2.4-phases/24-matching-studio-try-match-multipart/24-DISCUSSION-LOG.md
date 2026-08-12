# Phase 24: Matching Studio + Try-match Multipart - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-10
**Phase:** 24-Matching Studio + Try-match Multipart
**Areas discussed:** Studio body tier & rows, Chinese help/summary, Try-match sample shape, Evaluate BodySnapshot parity, Live-send honesty, FILENAME_CONTAINS scope
**Mode:** `--auto`

---

## Studio body tier & rows

| Option | Description | Selected |
|--------|-------------|----------|
| Third bodyTier `multipart` + Query/Header compact rows; ops = Phase 23 lock | Aligns MatchingRuleFields + FEATURES | ✓ |
| Nested under “whole” as another bodyMode | Confuses JSON_EQUAL/CONTAINS with parts rules | |
| WireMock-style nested multipartPatterns UI | Scope explosion | |

**User's choice:** [auto] Third bodyTier + compact rows
**Notes:** Exclusive with whole/path_assert; emit MULTIPART_FIELDS only.

---

## Chinese help/summary

| Option | Description | Selected |
|--------|-------------|----------|
| MULTIPART_FIELD_OP_HELP + rewrite body-tab (remove unsupported claim) | Phase 13/14 pattern | ✓ |
| Minimal tooltip only; leave body-tab stale | Leaves false “unsupported” guidance | |
| Invent FILENAME_CONTAINS help ahead of engine | Help/engine drift | |

**User's choice:** [auto] Op help from engine + rewrite body-tab
**Notes:** Caps, soft-miss, no binary equality, first-part-wins documented.

---

## Try-match sample shape

| Option | Description | Selected |
|--------|-------------|----------|
| Structured Sample.parts + UI field builder; no mime4j | STACK / PITFALLS recommended | ✓ |
| Raw multipart MIME paste + server MIME parse | Needs mime4j or fragile parser | |
| Evaluate-only via live loopback only | Weaker TRY-01; harder draft scope | |

**User's choice:** [auto] Structured parts + field builder
**Notes:** FEATURES “richer field editor later” — Phase 24 ships minimal builder required for TRY-01.

---

## Evaluate BodySnapshot parity

| Option | Description | Selected |
|--------|-------------|----------|
| TryMatchService builds parts-aware BodySnapshot; BodyMatcher only | TRY-01 + Phase 23 carrier | ✓ |
| Duplicate multipart match logic in TryMatchService | Drift risk | |
| Keep string BodySnapshot; pretend Content-Type enough | Still soft-miss on MULTIPART_FIELDS | |

**User's choice:** [auto] Parts-aware BodySnapshot via shared shape
**Notes:** Cap checks reuse mock-plane limits where practical.

---

## Live-send honesty

| Option | Description | Selected |
|--------|-------------|----------|
| Real multipart client when parts present; never fake string body; evaluate is hard gate | Honesty | ✓ |
| Always post body string even for multipart | Lies vs live mock | |
| Hide live button for multipart forever | Acceptable fallback only if client blocked | |

**User's choice:** [auto] Real multipart or honest disable/error
**Notes:** Evaluate parity is mandatory regardless.

---

## FILENAME_CONTAINS scope

| Option | Description | Selected |
|--------|-------------|----------|
| Keep deferred; UI 1:1 with Phase 23 ops | Scope control | ✓ |
| Add engine + UI FILENAME_CONTAINS in 24 | Extra engine surface mid-Studio phase | |

**User's choice:** [auto] Keep deferred
**Notes:** Phase 23 STATE noted deferral to 24; still not required for MPART-01/06/TRY-01.

---
