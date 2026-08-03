# IMEX compatibility (schemaVersion 1)

Operator and developer contract for config package import/export after `JSON_ASSERT` body matching.

## Overview

Config packages stay on **schemaVersion 1**. New body-match fields are additive. Older runtimes that do not understand `JSON_ASSERT` must **fail import clearly** — never silently drop unknown body types or assert rows.

## Additive fields

| Item | Contract |
|------|----------|
| Package version | Remains `schemaVersion: 1` (`ConfigPackageDocument.CURRENT_SCHEMA_VERSION`). No bump for this feature. |
| New body type | `JSON_ASSERT` is an additive `BodyMatchType` on nested `BodyRule`. |
| Assert rows | `asserts[]` (path / op / optional value) is additive on `BodyRule` for flat AND semantics. |
| Assert groups | `assertGroups[][]` (nested on `BodyRule` when `type=JSON_ASSERT`) is additive for OR-across-groups / AND-within-group semantics. When non-empty, groups take precedence over flat `asserts[]` (same as engine and save-time validator). |

Packages that only use historical types (including `JSON_PATH`) continue to validate on schemaVersion 1 unchanged.

## assertGroups operator contract (current runtime)

This runtime **validates** `assertGroups` on import (via `BranchConfigValidator`, same path as admin create/update):

- Rejects empty `assertGroups` lists, empty inner groups, blank paths, invalid ops, and cap violations (max **8** groups, **32** total assert rows).
- Surfaces failures as HTTP **400** ProblemDetail with `code: IMEX_VALIDATION` and nested paths such as `responses[0].bodyRule.assertGroups[1][0].path`.
- Does **not** silently accept malformed group shapes.

Round-trip expectation: export → import preserves `type: JSON_ASSERT` plus either flat `asserts[]` **or** multi-group `assertGroups` (not both for multi-group saves).

## Pre-OR runtime hazard

**Do not** import packages that rely on `assertGroups` into runtimes **without** OR-group support (pre–Phase 19 / v2.1 flat-AND only).

| Risk | Mechanism |
|------|-----------|
| Silent semantic downgrade | `MockConfig` uses `@JsonIgnoreProperties(ignoreUnknown = true)` for forward-compatible nested keys. A pre-OR runtime may **ignore** the unknown `assertGroups` property while keeping `type: JSON_ASSERT`. |
| Unsafe AND semantics | Without groups, the endpoint may match on flat `asserts[]` only (often absent on multi-group packages) or soft-miss — OR intent is lost without a visible import error. |

This is an **operator contract** (same risk class as other additive nested fields): deploy OR-capable runtimes before sharing multi-group packages. Flat `asserts[]`-only packages remain safe on older runtimes that understand `JSON_ASSERT`.

## Older runtimes

A runtime whose `BodyMatchType` enum does **not** include `JSON_ASSERT` **must fail import clearly** when a package contains that type (Jackson deserialize / validation error surfaced as a visible ProblemDetail / `IMEX_VALIDATION` or equivalent).

It must **never silently strip** unknown body types or assert rows. Silent strip is a **bug**, not a compatibility feature.

Documentation (this page) is the primary older-runtime deliverable for COMPAT-01; there is no separate “simulate old runtime” binary.

## Mechanism (ignoreUnknown keys vs unknown enums)

| Layer | Annotation / behavior | Meaning |
|-------|----------------------|---------|
| Package document | `ConfigPackageDocument` — `@JsonIgnoreProperties(ignoreUnknown = false)` | Unknown **top-level** keys are rejected. |
| Nested config | `MockConfig` — `@JsonIgnoreProperties(ignoreUnknown = true)` | Unknown **nested property keys** may be ignored for forward evolution of the document shape. |
| Body match type | `BodyMatchType` enum on `bodyRule.type` | An **unknown enum value** fails Jackson deserialize — intended **fail-loud** path. |

Do **not** enable “read unknown enum as null” or strip-on-unknown for body match types. Ignoring unknown **keys** on `MockConfig` is not a license to accept unknown **enum values** for `bodyRule.type`.

## Round-trip expectation

Current runtimes that understand `JSON_ASSERT` must round-trip type + flat `asserts[]` **and** multi-group `assertGroups` unchanged through export → import (schemaVersion **1**).

Historical `JSON_PATH` rows continue to round-trip **without** forced rewrite to `JSON_ASSERT` / `NOT_EMPTY`.

## OpenAPI import

This milestone does **not** require OpenAPI import to emit `JSON_ASSERT` or `assertGroups` drafts (**MATCH-F05 deferred**). OpenAPI → draft behavior stays as before — no JSON_ASSERT body rules are synthesized from OAS documents.

## Operator UI

The **Config Migration** page remains the operator surface for package import/export. This phase does not redesign multi-sibling MERGE UX.
