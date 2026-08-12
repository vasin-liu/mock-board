# Milestones

## v2.4 Multipart Matching + Log Near-Miss (Shipped: 2026-08-12)

**Phases completed:** 3 phases (23–25), 19 plans, 37 tasks  
**Closeout:** verified_closeout (all phase VERIFICATIONs passed 3/3+4/4+3/3; open-artifact audit clear; formal milestone audit not run)  
**Git range:** `v2.3` → `v2.4` — 90 commits · 132 files · +16,883 / −1,376  
**Timeline:** 2026-08-08 → 2026-08-12 (~4 days)

**Key accomplishments:**

- Multipart Engine — capped Parts parse; `MULTIPART_FIELDS` + PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS; Chinese diagnose; soft-miss over-cap; IMEX schemaVersion 1 fail-loud
- Matching Studio — Body tier「Multipart 字段」+ Chinese op help/summaries; try-match `Sample.parts` evaluate parity + real MultiValueMap live send
- Call-log Near-Miss — shared `NearMissSection`; `GET /api/logs/{id}/near-miss` recompute; honesty Alerts for absent/truncated/multipart-opaque; never BranchSelector / never persist

**Tech debt carried:** OPS-F01 podman; IMEX-F01 multi-sibling MERGE; MATCH-F04-EXT text/raw/XML; MATCH-F05/F07; FILENAME_CONTAINS; LOGN-F01 persist near-miss; NEAR-F01 mock 404 near-miss; historical config versioning for log diagnose

See [milestones/v2.4-ROADMAP.md](milestones/v2.4-ROADMAP.md), [milestones/v2.4-REQUIREMENTS.md](milestones/v2.4-REQUIREMENTS.md), [milestones/v2.4-phases/](milestones/v2.4-phases/).

---

## v2.3 Matching Debug Depth (Shipped: 2026-08-06)

**Phases completed:** 3 phases (20–22), 18 plans, 36 tasks  
**Closeout:** verified_closeout (all phase VERIFICATIONs passed; open-artifact audit clear; formal milestone audit not run)  
**Git range:** `v2.2` → `v2.3` — 130 commits · 111 files · +16,292 / −822  
**Timeline:** 2026-08-04 → 2026-08-05 (~2 days)

**Key accomplishments:**

- Request Snapshot — opt-in capture (default off), Auth/Cookie redact, UTF-8 body truncate ~64 KiB; GET log detail + Try Match seed with honesty Alerts
- Panel Near-Miss — `failedRules` / Body diagnose + `NearMissDiagnostics` (K=5); Try Match「接近命中的分支」; `BranchSelector` / logs / 404 untouched
- Confirmed Live Send — separate `/try-match/live` + `confirm:true`; loopback RestClient; Modal side-effect gate; dirty/create disables live; evaluate stays dry
- Call Logs expand — 请求快照 section with 「已截断」 Tag when present
- Parity UX — live result Tag「已保存配置 · mock 面」beside evaluate; soft call-log deep-link deferred P2

**Tech debt carried:** OPS-F01 podman; IMEX-F01 multi-sibling MERGE; MATCH-F04/F05/F07; MATCH-F08-LOG / NEAR-F01 Future; soft `requestLogId` deep-link

See [milestones/v2.3-ROADMAP.md](milestones/v2.3-ROADMAP.md), [milestones/v2.3-REQUIREMENTS.md](milestones/v2.3-REQUIREMENTS.md), [milestones/v2.3-phases/](milestones/v2.3-phases/).

---

## v2.2 Matching Studio (Shipped: 2026-08-04)

**Phases completed:** 3 phases (17–19), 14 plans, 28 tasks  
**Closeout:** verified_closeout (all phase VERIFICATIONs passed; milestone audit 13/13; UAT complete; Phase 19 SECURITY verified)  
**Git range:** `v2.1` → `v2.2` — 89 commits · 107 files · +14,880 / −1,475  
**Timeline:** 2026-07-30 → 2026-08-04 (~5 days)

**Key accomplishments:**

- Matching Studio Drawer IA — Tabs 匹配/响应/故障/试匹配, sticky method/path, field ownership split; D-10 Vitest gate green
- Try-match / dry-run — paste or call-log seed; draft-first evaluate-only; shared `EndpointIndexer`/`matchContext`/`AttributionBuilder`; no mock-plane traffic or log writes
- OR assert groups — BodyMatcher OR-of-AND + groups-win; validator 8/32 caps + nested ProblemDetail pointers
- Body UI — nested assert groups with 组内且、组间或; D-03 save policy (1→flat, 2+→assertGroups only)
- Attribution + IMEX — `||` between groups / `&&` within; Q/H stay AND; schemaVersion 1 round-trip + fail-loud docs

**Tech debt carried:** OPS-F01 podman; IMEX-F01 multi-sibling MERGE; MATCH-F04..F08 / TRY-F01 Future; 18/19 VALIDATION.md Nyquist paperwork lag

See [milestones/v2.2-ROADMAP.md](milestones/v2.2-ROADMAP.md), [milestones/v2.2-REQUIREMENTS.md](milestones/v2.2-REQUIREMENTS.md), [milestones/v2.2-MILESTONE-AUDIT.md](milestones/v2.2-MILESTONE-AUDIT.md), [milestones/v2.2-phases/](milestones/v2.2-phases/).

---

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
