# mock-board(第三方接口模拟与响应服务)

## What This Is

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 UI 配置 REST/HTTP 接口：按 method、path、query、header、body 多维匹配，在多个响应分支间确定性命中，返回静态、Handlebars 模板或 GraalJS 脚本动态响应，并可注入延迟、错误码与扩展故障（超时/RST/畸形）。配置持久化到 H2 或 PostgreSQL 供团队共享，保存后即时生效无需重启；支持版本化 JSON 导入导出与 OpenAPI 3.x 批量生成端点草稿。

## Core Value

打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠，其它一切都围绕它展开。

## Current State

**Shipped v2.0 (2026-07-29):** Production Power & Extensibility — Phases 8–12 + 12.1/12.2, 39 plans, 24/24 requirements, verified_closeout.

Delivered on top of v1.0 MVP: PostgreSQL deploy path, sandboxed JS responses, extended faults, config IMEX, OpenAPI bulk import, and audit polish.

**Phase 13 complete (2026-07-29):** `JSON_ASSERT` engine + admin API — 7-op AND-fold, soft miss, ASSERT_VALIDATION ProblemDetail, attribution; legacy `JSON_PATH` unchanged.

**Phase 14 complete (2026-07-30):** Body assert UI + in-editor help — Whole vs Path Segmented, assert rows + Chinese summaries, optional JSON_PATH→NOT_EMPTY convert, per-tab「匹配规则说明」+ op tooltips.

**Phase 15 complete (2026-07-30):** Query/Header MatchingRuleFields polish — compact rows, PRESENT/ABSENT hide/clear, quick-add 精确/存在/正则, Chinese summaries. Next: Phase 16 Compatibility + Verification Closeout.

## Current Milestone: v2.1 Matching UX + JSON Body Asserts

**Goal:** Make branch matching conditions faster to edit and easier to understand—especially JSON body via path + operator asserts—with in-editor help aligned to engine semantics.

**Target features:**
- `JSON_ASSERT` engine + API (EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX; AND across rows)
- Body path-assert form + legacy `JSON_PATH` compatibility and optional convert to `NOT_EMPTY`
- Query/Header row polish (quick-add, Chinese summaries)
- In-editor matching help (collapsible docs + operator tooltips)

**Design / plan:** `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`, `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md`

## Requirements

### Validated

- ✓ UI 新建 / 编辑 / 删除 Mock 接口（method + path）—— v1.0
- ✓ 列表浏览与搜索 Mock 接口 —— v1.0
- ✓ 多维度请求匹配（path/query/header/body + 优先级）—— v1.0
- ✓ 多响应分支按命中返回（状态码 / header / 体）—— v1.0
- ✓ 静态响应体（JSON / text 等）—— v1.0
- ✓ Handlebars 模板动态响应 + Faker 假数据 —— v1.0
- ✓ 故障注入：延迟与自定义错误，异步不阻塞 —— v1.0
- ✓ 配置持久化 H2 + JPA/Flyway 抽象 —— v1.0
- ✓ 保存即生效 + 并发安全快照切换 —— v1.0
- ✓ 调用日志与命中归因 UI —— v1.0
- ✓ PostgreSQL 可配置切换 + Flyway/Testcontainers + 部署文档 —— v2.0 (Phase 8)
- ✓ GraalJS 沙箱脚本响应 + Monaco + 失败可诊断 —— v2.0 (Phase 9)
- ✓ 扩展故障：超时 / 连接重置 / 畸形响应 —— v2.0 (Phase 10)
- ✓ 配置导入导出（版本化 JSON、合并/替换、冲突预览）—— v2.0 (Phase 11)
- ✓ OpenAPI 3.x 批量导入（预览勾选、SKIP/OVERWRITE、即时生效）—— v2.0 (Phase 12)

### Active

(See `.planning/REQUIREMENTS.md` for v2.1 REQ-IDs)

### Out of Scope

- WebSocket / 消息队列 / SOAP —— 仍聚焦 REST/HTTP
- 认证 / 加密 / 签名校验 —— auth header 仅作匹配维度；管理面登录后续里程碑
- Webhook 主动回调 —— Future NOTIF-01
- 直接嵌入 MockServer/WireMock —— 自研引擎保持演进自由
- 未沙箱脚本 —— 共享服务器等同 RCE 风险
- 实时多人协同编辑 —— 用持久化 + 导入导出替代
- Try-match / dry-run 面板 —— v2.1 非目标
- EndpointDrawer 全量信息架构重做 —— v2.1 仅 MatchingRuleFields 体验
- 强制 Flyway 改写历史 `JSON_PATH` —— 兼容保留 + 可选 UI 转换
- Podman 本地镜像构建 / IMEX multi-sibling MERGE UX —— 自 v2.0 结转，非本里程碑

## Context

**Shipped v1.0 (2026-07-01):** 7 phases, 39 plans, ~13k LOC (Java + TS/TSX), 138 commits over 12 days.

**Shipped v2.0 (2026-07-29):** 7 phase units (8–12 + 12.1/12.2), 39 plans, 208 commits since v1.0, ~+39k/−0.3k LOC across 411 files.

**Stack:** JDK 21, Spring Boot 4.1, Spring MVC + virtual threads, JPA/H2 + PostgreSQL profile, Flyway, Handlebars, GraalJS, React 19 + Ant Design 6 + Vite 8, Vitest + Playwright.

**Architecture:** 双端口隔离（admin / mock），不可变 `RoutingTable` 快照，GraalJS 沙箱脚本 bulkhead，异步故障调度，版本化 IMEX + OpenAPI import → 单次 `RouteRegistry.rebuild`。

**Milestone:** v2.1 Matching UX + JSON Body Asserts — planning. Source design approved 2026-07-29.

## Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x
- **Engine**: 自研 Mock 引擎，借鉴 WireMock/Mockoon
- **Storage**: H2 本地默认；PostgreSQL 生产可切换（已交付）
- **Deployment**: 服务器部署 + DB 共享配置
- **Scope**: REST/HTTP（v1–v2）；v2.1 为匹配编辑体验抛光，非新协议面

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| 自研 Mock 引擎，不嵌入 WireMock | 避免第三方数据模型约束 UI/DB 演进 | ✓ Good — 跨 v1/v2 扩展 |
| v1 聚焦 REST/HTTP | 收敛范围，做透核心链路 | ✓ Good — MVP 按期交付 |
| 模板优先，脚本后置 | 降门槛，复杂场景留 GraalJS | ✓ Good — Phase 9 交付 |
| H2 + 存储抽象 → PG profile | 免安装起步，生产可切换 | ✓ Good — Phase 8 |
| 双端口平面隔离 | 管理面不被 mock 路径吞掉 | ✓ Good |
| GraalJS deny-by-default + 静态扫描 | 共享服务器安全 | ✓ Good — Phase 9 |
| 扩展故障走 DelayScheduler | 与 Phase 6 一致不阻塞平面 | ✓ Good — Phase 10 |
| schemaVersion 1 IMEX + OAS 3.x only | 可演进契约；拒绝 Swagger 2 | ✓ Good — Phase 11–12 |
| v2.1 = structured body asserts + MatchingRuleFields polish | 比整抽屉重做 / try-match 更快交付可读可配 | — Pending |
| Legacy `JSON_PATH` keep + convert→`NOT_EMPTY` | 无强制迁移；旧配置继续命中 | — Pending |
| `REGEX` assert = find (partial) | 与常见「包含匹配」预期一致；help 写明 | — Pending |
| Multi-assert = AND | 与 Query/Header 列表语义一致 | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-07-29 — confirmed milestone v2.1 Matching UX + JSON Body Asserts*
