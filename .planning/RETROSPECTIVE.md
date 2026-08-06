# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v1.0 — MVP

**Shipped:** 2026-07-01
**Phases:** 7 | **Plans:** 39 | **Commits:** 138

### What Was Built

- Spring Boot 4.1 + JDK 21 双端口骨架，JPA/H2/Flyway 持久化与 PostgreSQL Testcontainers 验证
- UI 端到端闭环：新建接口 → mock 调用 → 静态响应，保存即生效
- 多维匹配引擎（method/path/query/header/body）+ 确定性优先级与兜底
- 多响应分支、完整编辑删除、状态码/header/体按分支返回
- Handlebars 模板 + Faker 动态响应与 Monaco 模板编辑器
- 异步故障注入（延迟/错误）不阻塞服务线程
- 调用日志、命中归因、过滤分页与 E2E 旅程

### What Worked

- 垂直切片 + 波次计划：每阶段交付可观察能力，始终可运行
- 不可变 RoutingTable 快照：并发安全且易于测试
- RED 优先集成测试（PlaneIsolationIT、LiveReloadIT）锁定核心契约
- Vitest + Playwright 双轨前端验证

### What Was Inefficient

- Phase 1/4 未跑 formal VERIFICATION.md，milestone close 需 override
- REQUIREMENTS.md 勾选与 traceability 表漂移，归档时需手工校正
- MILESTONES.md 自动抽取 accomplishments 含 plan 级噪音

### Patterns Established

- 管理面 / mock 面物理隔离（D-04）
- 两阶段匹配：endpoint 路由 + branch 选择（D-12）
- 异步 bulkhead 延迟调度（Phase 6）
- 有界异步日志写入（Phase 7）

### Key Lessons

1. 核心链路测试（create → call → assert）应在 Phase 2 即固化，后续阶段只加厚
2. 验证报告应与 execute-phase 同步关闭，避免 milestone 审计缺口
3. 需求 checkbox 应在 phase SUMMARY 完成时同步更新

### Cost Observations

- Timeline: 2026-06-19 → 2026-07-01（12 天）
- ~39 plans, ~45 min/plan average (inline sequential)

### Known Gaps (override closeout)

- No v1.0-MILESTONE-AUDIT.md run before close
- Phase 1, Phase 4: implementation complete, VERIFICATION.md missing

---

## Milestone: v2.0 — Production Power & Extensibility

**Shipped:** 2026-07-29  
**Phases:** 7 (8–12 + 12.1/12.2) | **Plans:** 39 | **Commits:** 208 since v1.0

### What Was Built

- PostgreSQL profile + Flyway/Testcontainers + DEPLOY.md (H2 default retained)
- GraalJS sandboxed script mode + Monaco + bulkhead executor
- Extended faults: gateway timeout, FIN vs RST, malformed presets
- Versioned IMEX (MERGE/REPLACE, conflict preview, LIVE rebuild)
- OpenAPI 3.x import wizard (preview → select → commit → live)
- Audit closure: IMEX/OAS WR polish; Nyquist/FAULT-08 hygiene; podman parked

### What Worked

- Vertical slices with Nyquist VALIDATION gates before phase close
- Milestone audit → insert decimal cleanup phases (12.1/12.2) before archive
- Re-verify when SUMMARY mtime marks VERIFICATION stale (12.1)

### What Was Inefficient

- Phase 8 Nyquist left draft until late hygiene phase
- Podman verify blocked twice by host toolchain (compose stub, gzip)
- MILESTONES auto-extract dumped plan-level noise (trimmed on close)

### Patterns Established

- Config package `schemaVersion` + RFC 7807 IMEX errors
- OpenAPI DocumentGate hard-fail external `$ref` / Swagger 2
- Persistable import flag cleared on `@PostPersist`/`@PostLoad`
- Early payload-size interceptor shared by IMEX + OAS paths

### Key Lessons

1. Run `/gsd-audit-milestone` before complete; insert cleanup decimals for WR-* rather than override
2. Keep VERIFICATION mtime after final SUMMARY write (or re-verify)
3. Park env-blocked ops (podman) with concrete exit codes in STATE Deferred

### Cost Observations

- Timeline: 2026-07-01 → 2026-07-29 (~28 days)
- 39 plans / 57 tasks; two inserted hygiene phases after audit

### Known Gaps (verified closeout)

- Podman local image build deferred (non-blocking)
- Multi-sibling MERGE product UX deferred

---

## Milestone: v2.1 — Matching UX + JSON Body Asserts

**Shipped:** 2026-07-30  
**Phases:** 4 (13–16) | **Plans:** 16 | **Closeout:** verified_closeout

### What Was Built

- `JSON_ASSERT` domain + BodyMatcher 7-op AND-fold + soft miss; admin ASSERT_VALIDATION ProblemDetail
- Body path-assert UI (Whole vs Path), Chinese summaries, optional JSON_PATH→NOT_EMPTY convert
- Collapsible「匹配规则说明」+ op/type tooltips locked to engine matrix
- Query/Header compact rows, quick-add 精确/存在/正则, Chinese per-row summaries
- IMEX schemaVersion 1 round-trip + fail-loud docs + verify cmds A–E green

### What Worked

- Engine-first (Phase 13) froze op matrix before UI/help — zero semantic drift
- Shared matchSummaries / matchingHelp ownership kept Q/H and Body copy consistent
- Milestone audit after Phase 16 VERIFICATION enabled clean verified_closeout (no decimal cleanup needed)

### What Was Inefficient

- Host Vitest worker instability required maxWorkers=1 + teardownTimeout tuning
- Windows `surefire.skip` + verify still ran Surefire — documented deviation; gate via Failsafe

### Patterns Established

- Additive BodyRule.asserts JSON field (no Flyway) for new match types
- Help copy owned by matchingHelp; summaries by matchSummaries (no circular imports)
- COMPAT docs primary for older-runtime contract; no simulator required

### Key Lessons

1. Freeze matcher semantics before authoring in-editor help — HELP becomes a testable mirror
2. Keep legacy match types executable + optional UI convert instead of forced migration
3. Closeout verify cmds should record host quirks explicitly so audit can still pass

### Cost Observations

- Timeline: 2026-07-29 → 2026-07-30 (~2 days intensive)
- 16 plans / 4 phases; UI-heavy Phases 14–15 after thin engine Phase 13

### Known Gaps (verified closeout)

- OPS-F01 / IMEX-F01 / MATCH-F01..F05 remain Future Requirements

---

## Milestone: v2.2 — Matching Studio

**Shipped:** 2026-08-04  
**Phases:** 3 | **Plans:** 14 | **Commits:** 89 since v2.1

### What Was Built

- Matching Studio Drawer IA — Tabs 匹配/响应/故障/试匹配 + sticky identity + field ownership split
- Try-match dry-run — paste / log seed, draft-first, shared EndpointIndexer + matchContext, no mock-plane side effects
- OR assert groups — BodyMatcher OR-of-AND, validator caps + nested ProblemDetail, UI 组内且/组间或, attribution `||`, IMEX round-trip

### What Worked

- Sequential Studio → Try → OR kept coupling explicit and avoided premature engine OR
- Shared matching/attribution path made try-match parity cheap (TRY-03/05)
- Milestone audit + UAT + SECURITY before archive kept verified_closeout clean

### What Was Inefficient

- Phases 18–19 VALIDATION.md left draft after VERIFICATION/UAT (Nyquist paperwork lag)
- Verifier shell JDK 8 vs project JDK 21 caused Failsafe IT skips in some runs
- Duplicate SECURITY commits during secure-phase handoff noise

### Patterns Established

- Evaluate-only try-match as first-class admin API (no MockDispatch / RequestLogWriter)
- Additive assertGroups with groups-win + D-03 single-group flatten on save
- Chinese locked vocabulary (组内且、组间或) mirrored in help + summaries

### Key Lessons

1. Prefer shared engine paths for dry-run over a parallel matcher — attribution and OR semantics come free
2. Close VALIDATION.md when VERIFICATION passes, or audit will flag Nyquist PARTIAL as debt
3. Keep OR scoped to body assert groups only — expanding to Q/H implies product-wide semantics change

### Cost Observations

- Timeline: 2026-07-30 → 2026-08-04 (~5 days)
- 14 plans / 3 phases; UI-heavy 17+19 after thin try-match service waves

### Known Gaps (verified closeout)

- MATCH-F04..F08 / TRY-F01 / OPS-F01 / IMEX-F01 remain Future
- 18/19 VALIDATION.md Nyquist paperwork; optional TryMatch assertGroups IT

---

## Milestone: v2.3 — Matching Debug Depth

**Shipped:** 2026-08-06  
**Phases:** 3 (20–22) | **Plans:** 18 | **Commits:** 130 since v2.2

### What Was Built

- Opt-in request snapshots on call logs (default off, Auth/Cookie redact, ~64 KiB UTF-8 truncate) + Try Match seed + Call Logs expand
- Panel near-miss: Query/Header `failedRules`, Body diagnose (组内且/组间或), `NearMissDiagnostics` K=5, Try Match List — winner path untouched
- Confirmed live send: separate `/try-match/live`, server `confirm`, loopback RestClient, Modal side-effect gate, dirty/create disable; evaluate stays dry

### What Worked

- Dependency-safe order (snapshot → near-miss → live) kept diagnose fixtures and destructive CTA sequenced
- Shared `matchesRule` / `evalOne` for diagnose distance — no BranchSelector drift
- Separate live DTOs/endpoint preserved Phase 18 evaluate contract (LIVE-04 ITs)

### What Was Inefficient

- Parallel Wave agents raced on BodyMatcher (imports/duplicate diagnose) — needed orchestrator restore
- Formal `/gsd-audit-milestone` skipped; close relied on per-phase VERIFICATION
- Soft call-log deep-link deferred mid-phase (acceptable P2, but LIVE-03 correlation UX incomplete)

### Patterns Established

- Diagnose helpers share production match predicates (NEAR-04 invariant)
- Destructive admin actions: secondary CTA + Modal + server confirm flag + saved-registry-only
- SSRF-safe live probe: hard-code loopback host + configured mock.port only

### Key Lessons

1. Never let near-miss ranking touch `BranchSelector` — keep a single diagnose call site on evaluate
2. Live send must not reuse evaluate request shape (no draft/scope) — reject at DTO/JsonNode gate
3. Prefer serial ownership of hot matcher files when waves share a class

### Cost Observations

- Timeline: 2026-08-04 → 2026-08-05 (~2 days)
- 18 plans / 3 phases; Windows Vitest needs `--maxWorkers=1` for stability

### Known Gaps (verified closeout)

- No `v2.3-MILESTONE-AUDIT.md` (open-artifact audit clear; phases verified)
- Soft `requestLogId` / 「打开调用日志」deep-link P2
- MATCH-F04/F05/F07, MATCH-F08-LOG, NEAR-F01, OPS-F01, IMEX-F01 remain Future

---

## Cross-Milestone Trends

### Process Evolution

| Milestone | Sessions | Phases | Key Change |
|-----------|----------|--------|------------|
| v1.0 | — | 7 | GSD wave-based execute; yolo mode milestone close |
| v2.0 | — | 7 (+2 inserted) | Milestone audit → decimal cleanup → verified_closeout |
| v2.1 | — | 4 | Engine-first UX polish; audit clean → verified_closeout (no decimals) |
| v2.2 | — | 3 | Studio → try-match → OR; UAT+SECURITY before archive |
| v2.3 | — | 3 | Snapshot → near-miss → live; phase VERIFICATION close (no formal audit) |

### Cumulative Quality

| Milestone | Backend IT | Frontend E2E | Notes |
|-----------|------------|----------------|-------|
| v1.0 | RequestLogIT, BranchDispatchIT, LiveReloadIT, … | Playwright journeys per phase | Nyquist validation on Phases 5–7 |
| v2.0 | MigrationPostgresIT, ScriptSandboxIT, ExtendedFaultDispatchIT, ImportExport*, OpenApi* | Playwright imex/openapi/faults | Nyquist compliant all v2 phases |
| v2.1 | BodyMatcherTest, BranchDispatchIT JSON_ASSERT, ImportExportRoundTripIT | Vitest MatchingRuleFields / EndpointDrawer | Nyquist compliant 13–16 |
| v2.2 | TryMatchApiTest, BodyMatcherTest OR, ImportExportRoundTripIT assertGroups | Vitest TryMatchPanel / MatchingRuleFields / EndpointDrawer | Nyquist PARTIAL (18/19 VALIDATION draft) |
| v2.3 | RequestLogIT SnapshotCapture, NearMissDiagnosticsTest, TryMatchLive* | Vitest TryMatchPanel / CallLogs / EndpointDrawer | Phase VERIFICATION 20–22 PASSED |

### Top Lessons (Verified Across Milestones)

1. Immutable snapshot + atomic swap is the right concurrency model for live config reload
2. Dual-port isolation prevents admin/mock routing accidents
3. Audit-then-insert cleanup beats override_closeout for advisory WR debt
4. Freeze engine semantics before UI help copy to avoid drift
5. Dry-run should share live match/attribution paths — duplicate matchers drift
6. Destructive try-match actions need separate endpoint + confirm + saved-only scope
