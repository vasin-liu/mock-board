# Milestones

## v2.1 Matching UX + JSON Body Asserts (Shipped: 2026-07-30)

**Phases completed:** 4 phases (13–16), 16 plans  
**Closeout:** verified_closeout (all phase VERIFICATIONs passed; milestone audit 14/14)  
**Timeline:** 2026-07-29 → 2026-07-30  

**Key accomplishments:**

- `JSON_ASSERT` engine + admin API — 7-op AND-fold, soft miss, ASSERT_VALIDATION ProblemDetail; legacy `JSON_PATH` unchanged
- Body path-assert UI — Whole vs Path tiers, Chinese summaries, optional JSON_PATH→NOT_EMPTY convert
- In-editor matching help — collapsible「匹配规则说明」+ op/type tooltips aligned to BodyMatcherTest matrix
- Query/Header MatchingRuleFields polish — compact rows, quick-add 精确/存在/正则, Chinese per-row summaries
- IMEX compatibility — schemaVersion 1 additive round-trip; fail-loud docs; verify cmds A–E green

**Tech debt carried:** OPS-F01 podman local image build; IMEX-F01 multi-sibling MERGE UX; MATCH-F01..F05 future matching features

See [milestones/v2.1-ROADMAP.md](milestones/v2.1-ROADMAP.md), [milestones/v2.1-REQUIREMENTS.md](milestones/v2.1-REQUIREMENTS.md), [milestones/v2.1-MILESTONE-AUDIT.md](milestones/v2.1-MILESTONE-AUDIT.md), [milestones/v2.1-phases/](milestones/v2.1-phases/).

---

## v2.0 Production Power & Extensibility (Shipped: 2026-07-29)

**Phases completed:** 7 phases, 39 plans, 57 tasks  
**Closeout:** verified_closeout (all phase VERIFICATIONs passed; 12.1 re-verified after stale SUMMARY mtime)  
**Git range:** `v1.0` → `v2.0` — 208 commits · 411 files · +38,749 / −334  
**Timeline:** 2026-07-01 → 2026-07-29 (~28 days)

**Key accomplishments:**

- PostgreSQL production profile — Flyway + Testcontainers vertical slice; H2 remains local default
- GraalJS sandboxed script responses — deny-by-default Context, Monaco editor, failure diagnostics
- Extended fault injection — timeout / RST / malformed presets on DelayScheduler without blocking the mock plane
- Versioned config import/export — MERGE/REPLACE, conflict preview, LIVE RouteRegistry rebuild
- OpenAPI 3.x bulk import — preview/select/commit wizard with SKIP/OVERWRITE and config-is-live proof
- Audit polish (12.1/12.2) — IMEX/OAS WR-* closed; Phase 8 Nyquist + FAULT-08 archive; podman deferred

**Tech debt carried:** Podman local image build (compose stub + missing gzip); multi-sibling MERGE UX

See [RETROSPECTIVE.md](RETROSPECTIVE.md), [milestones/v2.0-ROADMAP.md](milestones/v2.0-ROADMAP.md), [milestones/v2.0-REQUIREMENTS.md](milestones/v2.0-REQUIREMENTS.md), [milestones/v2.0-phases/](milestones/v2.0-phases/).

---

## v1.0 MVP (Shipped: 2026-07-01)

**Phases completed:** 7 phases, 39 plans, 37 tasks

**Key accomplishments:**

- Shipped full REST/HTTP mock-board MVP: UI configure → live mock → response
- Multidimensional matching with deterministic priority and fallback
- Multi-branch responses with edit/delete and per-branch status/headers/body
- Handlebars templates + Faker for dynamic responses
- Async fault injection (delay/errors) without blocking threads
- Call logs with match attribution, filters, and E2E coverage

**Closeout:** override_closeout — Phase 1 & 4 lack VERIFICATION.md; no milestone audit run.

See [RETROSPECTIVE.md](RETROSPECTIVE.md) and [milestones/v1.0-ROADMAP.md](milestones/v1.0-ROADMAP.md).

---
