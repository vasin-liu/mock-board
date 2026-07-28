# Roadmap: mock-board

## Milestones

- ✅ **v1.0 MVP** — Phases 1–7 ([shipped 2026-07-01](milestones/v1.0-ROADMAP.md))
- ✅ **v2.0 Production Power & Extensibility** — Phases 8–12 + 12.1/12.2 (ready to archive — run `/gsd-complete-milestone v2.0`)

## Overview (v2.0)

在 v1.0 REST/HTTP MVP 之上，按「生产就绪 → 引擎能力 → 运维与接入」顺序加厚：先完成 PostgreSQL 切换与验证，再交付 GraalJS 沙箱脚本与扩展故障，最后补上配置导入导出与 OpenAPI 批量生成。每阶段保持可运行、可测试的垂直切片。

## Phases

**Phase Numbering:** Continues from v1.0 (last phase: 7).

- [x] **Phase 8: PostgreSQL 生产数据库** — 可配置切换 H2/PG，Flyway 双库验证，部署文档
- [x] **Phase 9: GraalJS 脚本化响应** — 沙箱 JS 动态响应 + Monaco 编辑器 + 失败可诊断 (completed 2026-07-08)
- [x] **Phase 10: 扩展故障注入** — 超时、连接重置、畸形响应，异步不阻塞 (completed 2026-07-21)
- [x] **Phase 11: 配置导入导出** — 版本化 JSON、合并/替换、冲突预览 (completed 2026-07-24)
- [x] **Phase 12: OpenAPI 批量导入** — OpenAPI 3.x 解析，选择性生成端点草稿 (completed 2026-07-24)
- [x] **Phase 12.1: Address tech debt: IMEX/OAS WR polish** (INSERTED) — close advisory WR-* + H2 isolation from v2.0 audit (completed 2026-07-28)
- [x] **Phase 12.2: Address tech debt: Phase 8 Nyquist + FAULT-08 UI-SPEC + podman** (INSERTED) — remaining light advisory debt before v2.0 archive (completed 2026-07-28)

## Phase Details

### Phase 8: PostgreSQL 生产数据库

**Goal:** 团队可通过配置将 mock-board 部署到 PostgreSQL，Flyway 与集成测试在 PG 上通过，H2 仍可用于本地开发。
**Depends on:** v1.0 Phase 1 (storage abstraction)
**Requirements:** DATA-04, DATA-05, DATA-06, DATA-07
**Success Criteria:**

1. 通过 `spring.profiles` 或等价配置切换 H2 与 PostgreSQL，应用正常启动
2. 全部 Flyway 迁移在 Testcontainers PostgreSQL 集成测试中通过
3. Actuator 或健康端点反映数据库连接状态
4. 文档说明 PG 连接参数、示例 `application-postgres.yml` 及从 H2 迁移路径（导出/导入或重新配置）
5. 本地开发默认仍为 H2，无破坏性变更

**UI hint:** no

### Phase 9: GraalJS 脚本化响应

**Goal:** 用户可为响应分支编写沙箱 JavaScript，访问请求上下文生成动态响应；执行失败可诊断且不拖垮 mock 平面。
**Depends on:** v1.0 Phase 5 (template mode), Phase 7 (logging)
**Requirements:** DYN-03, DYN-04, DYN-05, DYN-06, DYN-07
**Success Criteria:**

1. 用户在 UI 选择「脚本」模式，用 JS 返回 status/headers/body
2. 脚本在 GraalJS 沙箱执行：无 FS/网络/主机反射；超时后终止
3. 脚本可访问 method、path、query、header、body 及匹配元数据
4. 脚本异常返回结构化错误响应，调用日志记录失败原因
5. Monaco 编辑器提供 JS 高亮；模板与脚本模式可清晰切换
6. 自动化测试覆盖沙箱边界（拒绝 `Java.type`、超时）及成功路径

**UI hint:** yes

**Plans:** 7/7 plans complete

Plans:
**Wave 1**

- [x] 09-01-PLAN.md — GraalJS Maven deps + sandbox Context factory + static scanner

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 09-02-PLAN.md — ScriptRenderService: request context, bindings, compile cache, execution

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 09-03-PLAN.md — Sandbox integration gate (ScriptSandboxIT)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 09-05-PLAN.md — Flyway V4 log generalization + entity/DTO/event chain

**Wave 5** *(blocked on Wave 4 completion)*

- [x] 09-04-PLAN.md — Dispatch integration: BodyMode.SCRIPT, filter pipeline, admin validation

**Wave 6** *(blocked on Wave 5 completion)*

- [x] 09-06-PLAN.md — Admin UI: 3-way Segmented, ResponseBodyEditor, cheat sheet, call logs

**Wave 7** *(blocked on Wave 6 completion)*

- [x] 09-07-PLAN.md — E2E script journeys + full phase verification gate

### Phase 10: 扩展故障注入

**Goal:** 在现有延迟/错误码基础上，支持超时断连、连接重置、畸形响应等高级故障模式，且异步调度不阻塞。
**Depends on:** v1.0 Phase 6 (fault injection)
**Requirements:** FAULT-04, FAULT-05, FAULT-06, FAULT-07, FAULT-08
**Success Criteria:**

1. 用户可为分支配置超时类故障（延迟后断连或网关超时响应）
2. 用户可配置连接重置类故障，客户端观察到 RST/异常断开
3. 用户可选择畸形响应预设（截断 body、错误 Content-Length、无效 JSON 等）
4. 扩展故障与 Phase 6 一样经异步调度，压测下 mock 平面线程不被占满
5. UI 展示故障类型选项及简要行为说明
6. 集成测试验证至少两种扩展故障的可观测行为

**UI hint:** yes

**Plans:** 6/6 plans complete

Plans:
**Wave 1**

- [x] 10-01-PLAN.md — Flat faultMode model + cross-field validation + API reject tests

**Wave 2** *(blocked on Wave 1 / 10-01)*

- [x] 10-02-PLAN.md — MalformedResponseFactory + TomcatConnectionFaults (close vs RST)
- [x] 10-05-PLAN.md — EndpointDrawer fault Select, Alert, Tags, help + Vitest

**Wave 3** *(blocked on 10-02)*

- [x] 10-03-PLAN.md — ExtendedFaultExecutor + async gate + observable FaultDispatch IT

**Wave 4** *(blocked on 10-03)*

- [x] 10-04-PLAN.md — LIVE-01 reload + saturation regression + minimal call-log attribution

**Wave 5** *(blocked on 10-03 + 10-04 + 10-05)*

- [x] 10-06-PLAN.md — Playwright extended-fault journey + phase verification gate

### Phase 11: 配置导入导出

**Goal:** 用户可备份、迁移、版本化管理 Mock 配置 JSON，支持合并/全量替换及冲突预览。
**Depends on:** v1.0 Phase 2–4 (config model)
**Requirements:** IMEX-01, IMEX-02, IMEX-03, IMEX-04, IMEX-05
**Success Criteria:**

1. 用户可导出全部或选定端点为带 schema 版本的 JSON 文件
2. 用户可导入 JSON，选择合并或全量替换策略
3. 导入前展示 path+method / ID 冲突预览，确认后执行
4. admin API 提供 import/export 端点，校验失败返回可恢复的错误信息
5. UI 有明确成功/失败反馈；导入后配置即时生效
6. 往返测试：导出 → 清空/新环境 → 导入 → 调用验证

**UI hint:** yes

**Plans:** 9/9 plans complete

Plans:
**Wave 1**

- [x] 11-01-PLAN.md — Wave 0 Nyquist stubs + golden IMEX fixtures

**Wave 2** *(blocked on 11-01)*

- [x] 11-02-PLAN.md — IMEX package DTOs and enums

**Wave 3** *(blocked on 11-02)*

- [x] 11-03-PLAN.md — IMEX validation errors + max-bytes config

**Wave 4** *(blocked on 11-03)*

- [x] 11-04-PLAN.md — Export API — schemaVersion package + anonymize + selection

**Wave 5** *(blocked on 11-04)*

- [x] 11-05-PLAN.md — Preview API — ID then path+method conflicts (read-only)

**Wave 6** *(blocked on 11-05)*

- [x] 11-06-PLAN.md — Import commit — MERGE/REPLACE transactional + LIVE rebuild

**Wave 7** *(blocked on 11-06)*

- [x] 11-07-PLAN.md — UI client imex.ts + App nav /migration + list refetch

**Wave 8** *(blocked on 11-07)*

- [x] 11-08-PLAN.md — ConfigMigrationPage — export/import UX per UI-SPEC

**Wave 9** *(blocked on 11-08)*

- [x] 11-09-PLAN.md — Phase gate — Vitest + RoundTrip IT + Playwright LIVE journey

### Phase 12: OpenAPI 批量导入

**Goal:** 用户上传 OpenAPI 3.x 规范，选择性批量生成可编辑的 Mock 端点草稿并即时生效。
**Depends on:** Phase 11 (optional: export round-trip), v1.0 Phase 2 (endpoint CRUD)
**Requirements:** OAS-01, OAS-02, OAS-03, OAS-04, OAS-05
**Success Criteria:**

1. 用户可上传或粘贴 OpenAPI 3.x JSON/YAML
2. 系统解析 operations，用户可勾选要生成的 path/method
3. 生成的端点含示例状态码及基于 schema 的示例 body
4. 生成端点写入 DB 后立即可调通；可在 UI 继续编辑
5. 不支持的特性（callbacks、webhooks、非 HTTP）跳过并提示
6. E2E 或集成测试：样例 OpenAPI → 生成 → HTTP 调用命中

**UI hint:** yes

**Plans:** 8/8 plans complete

Plans:
**Wave 1**

- [x] 12-01-PLAN.md — Wave 0 Nyquist stubs + OAS fixtures + swagger-parser dep

**Wave 2** *(blocked on 12-01)*

- [x] 12-02-PLAN.md — OpenAPI DTOs + DocumentGate (version / max-bytes / Swagger2 reject)
- [x] 12-03-PLAN.md — SchemaExampleGenerator + OperationMapper + UnsupportedScanner

**Wave 3** *(blocked on 12-02 + 12-03)*

- [x] 12-04-PLAN.md — Preview API — parse ops, conflicts, unsupported warnings

**Wave 4** *(blocked on 12-04)*

- [x] 12-05-PLAN.md — Import commit — SKIP/OVERWRITE transactional + LIVE rebuild

**Wave 5** *(blocked on 12-05)*

- [x] 12-06-PLAN.md — UI client openapi.ts + App nav /openapi + SpaFallback

**Wave 6** *(blocked on 12-06)*

- [x] 12-07-PLAN.md — OpenApiImportPage — upload/paste, tag groups, conflict, success

**Wave 7** *(blocked on 12-07)*

- [x] 12-08-PLAN.md — Phase gate — LiveIT + Playwright OAS journey + suite green

### Phase 12.1: Address tech debt: IMEX/OAS WR polish (INSERTED)

**Goal:** Close advisory tech debt from the v2.0 milestone audit so IMEX/OpenAPI import paths are production-hardened before archive — fix WR-* correctness/UX issues and shared-file H2 test isolation; optionally tidy Phase 8 Nyquist draft.
**Depends on:** Phase 11, Phase 12
**Requirements:** (audit closure — no new REQ-IDs; hardens IMEX-02/05, OAS-04 and test hygiene)
**Success Criteria:**

1. IMEX WR-01: `newForImport` cleared after persist so MERGE same-batch duplicate method+path does not re-persist
2. IMEX/OAS WR-02/WR-03 (shared): reject oversize payloads before full deserialize where practical; REPLACE UI does not show ignored MERGE action Selects
3. OAS WR-01: OVERWRITE updates the correct conflicted method+path row (or all duplicates are prevented/documented with test)
4. OAS WR-02: import failure messaging does not claim DB unchanged when post-commit rebuild failed
5. ENV-H2-FILE / IMEX test hygiene: ApiTests that REPLACE do not leave `./data/mockboard` seed-broken for later surefire tests (temp DB, DirtiesContext, or seed restore)
6. Automated regression tests cover the fixed WR paths; advisory items explicitly deferred (FAULT-08 UI-SPEC, podman, Phase 8 Nyquist) are listed in STATE Deferred Items if not done

**UI hint:** yes (ConfigMigrationPage REPLACE actions; OpenAPI failure Alert copy)

**Plans:** 3 plans

Plans:

- [x] 12.1-01-PLAN.md — Backend: PostPersist + early maxBytes + OAS multi-row reject
- [x] 12.1-02-PLAN.md — UI: REPLACE hide Selects + OpenAPI failure copy split
- [x] 12.1-03-PLAN.md — H2 isolation for REPLACE wipe + phase gate

### Phase 12.2: Address tech debt: Phase 8 Nyquist + FAULT-08 UI-SPEC + podman (INSERTED)

**Goal:** Close remaining light advisory debt from the post-12.1 v2.0 milestone audit so archive can proceed with Nyquist coverage complete and deferred hygiene items resolved or explicitly parked.
**Depends on:** Phase 12.1
**Requirements:** (audit closure — no new REQ-IDs; hardens DATA-*/FAULT-08 verification hygiene)
**Success Criteria:**

1. Phase 8 `08-VALIDATION.md` is Nyquist-complete (`nyquist_compliant: true`, `wave_0_complete: true`) or explicitly documented as out-of-scope with STATE Deferred note
2. Phase 8 verification gate notes no longer leave unexplained `skipped_frontend_npm` (run or document waiver)
3. FAULT-08 UI-SPEC Tag/help readability human sign-off recorded in UAT/VERIFICATION, or deferred to next milestone with rationale
4. Podman/ghcr local image verify either green once or deferred with network/blocker note in STATE
5. Re-audit shows zero open WR-* style blockers; remaining items (if any) are backlog-only

**UI hint:** yes (FAULT-08 branch fault Tag/help chrome only)

**Plans:** 3 plans

Plans:

- [ ] 12.2-01-PLAN.md — Wave 1: Phase 8 Nyquist + frontend npm waiver (D-01..D-04)
- [ ] 12.2-02-PLAN.md — Wave 2: FAULT-08 archive sign-off (D-05..D-06)
- [ ] 12.2-03-PLAN.md — Wave 3: Podman attempt + STATE defer + audit refresh (D-07..D-09)

## Progress (v2.0)

| Phase | Milestone | Plans | Status | Completed |
|-------|-----------|-------|--------|-----------|
| 8. PostgreSQL 生产数据库 | v2.0 | 3/3 | Complete    | 2026-07-02 |
| 9. GraalJS 脚本化响应 | v2.0 | 7/7 | Complete    | 2026-07-08 |
| 10. 扩展故障注入 | v2.0 | 6/6 | Complete    | 2026-07-28 |
| 11. 配置导入导出 | v2.0 | 9/9 | Complete    | 2026-07-24 |
| 12. OpenAPI 批量导入 | v2.0 | 8/8 | Complete    | 2026-07-24 |
| 12.1 IMEX/OAS WR polish | v2.0 | 3/3 | Complete    | 2026-07-28 |

## v1.0 Archive

<details>
<summary>✅ v1.0 MVP (Phases 1–7) — SHIPPED 2026-07-01</summary>

Full phase details: [milestones/v1.0-ROADMAP.md](milestones/v1.0-ROADMAP.md)

Phase artifacts archived: [milestones/v1.0-phases/](milestones/v1.0-phases/)

</details>

---
*Roadmap created: 2026-07-01 — milestone v2.0*
