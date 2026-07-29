# Milestones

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
