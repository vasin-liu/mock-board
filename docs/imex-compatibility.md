# IMEX compatibility (schemaVersion 1)

Operator and developer contract for config package import/export after `JSON_ASSERT` body matching.

## Overview

Config packages stay on **schemaVersion 1**. New body-match fields are additive. Older runtimes that do not understand `JSON_ASSERT` must **fail import clearly** — never silently drop unknown body types or assert rows.

## Additive fields

| Item | Contract |
|------|----------|
| Package version | Remains `schemaVersion: 1` (`ConfigPackageDocument.CURRENT_SCHEMA_VERSION`). No bump for this feature. |
| New body type | `JSON_ASSERT` is an additive `BodyMatchType` on nested `BodyRule`. |
| Assert rows | `asserts[]` (path / op / optional value) is additive on `BodyRule`. |

Packages that only use historical types (including `JSON_PATH`) continue to validate on schemaVersion 1 unchanged.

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

Current runtimes that understand `JSON_ASSERT` must round-trip type + `asserts[]` unchanged through export → import.

Historical `JSON_PATH` rows continue to round-trip **without** forced rewrite to `JSON_ASSERT` / `NOT_EMPTY`.

## OpenAPI import

This milestone does **not** require OpenAPI import to emit `JSON_ASSERT` drafts (MATCH-F05 deferred). OpenAPI → draft behavior stays as before.

## Operator UI

The **Config Migration** page remains the operator surface for package import/export. This phase does not redesign multi-sibling MERGE UX.
