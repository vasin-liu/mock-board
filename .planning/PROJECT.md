# mock-board(第三方接口模拟与响应服务)

## What This Is

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 UI 配置 REST/HTTP 接口：按 method、path、query、header、body 多维匹配（含 `JSON_ASSERT` 路径断言与 Query/Header 紧凑编辑），在多个响应分支间确定性命中，返回静态、Handlebars 模板或 GraalJS 脚本动态响应，并可注入延迟、错误码与扩展故障（超时/RST/畸形）。配置持久化到 H2 或 PostgreSQL 供团队共享，保存后即时生效无需重启；支持版本化 JSON 导入导出与 OpenAPI 3.x 批量生成端点草稿。

## Core Value

打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠，其它一切都围绕它展开。

## Current State

**Shipped v2.1 (2026-07-30):** Matching UX + JSON Body Asserts — Phases 13–16, 16 plans, 14/14 requirements, verified_closeout.

Delivered on top of v2.0: `JSON_ASSERT` engine/API, Body path-assert UI + in-editor help, Query/Header MatchingRuleFields polish, IMEX additive compatibility + verification suite green.

Prior: **v2.0 (2026-07-29)** Production Power & Extensibility; **v1.0 (2026-07-01)** REST/HTTP MVP.

## Current Milestone: v2.2 Matching Studio

**Goal:** 把 EndpointDrawer 重做成可扫读的匹配工作台，内嵌试匹配（样例/日志回放），并在引擎侧支持 assert 的 OR 组。

**Target features:**
- EndpointDrawer 近全量 IA 重做 — 重组 Matching / Responses / Faults，并接入试匹配面板
- 试匹配 / dry-run — 粘贴样例请求，或回放最近一条调用日志；展示命中分支 + 归因
- OR across assert groups（MATCH-F03）— JSON body 断言支持 OR 组；组内 AND 语义保持

**Delivery order:** 抽屉 IA → 试匹配 → OR 断言引擎/UI

**Out this milestone:** Multipart/非 JSON（MATCH-F04）；OAS→JSON_ASSERT；IMEX multi-sibling MERGE；Podman；面板内「真发」mock 请求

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
- ✓ `JSON_ASSERT` 引擎 + Admin API（7-op AND、软 miss、ProblemDetail）—— v2.1 (Phase 13)
- ✓ Body 路径断言 UI + 中文摘要 + 可选 JSON_PATH→NOT_EMPTY —— v2.1 (Phase 14)
- ✓ 匹配规则页内说明 + 算子 tooltip（对齐 BodyMatcherTest）—— v2.1 (Phase 14)
- ✓ Query/Header 紧凑行 + 快捷添加 + 中文摘要 —— v2.1 (Phase 15)
- ✓ IMEX schemaVersion 1 可加性 round-trip + 文档 fail-loud + 验证门禁 —— v2.1 (Phase 16)

### Active

- EndpointDrawer Matching Studio IA + 试匹配面板（粘贴 / 日志回放）
- JSON_ASSERT OR 组（引擎 + UI）；multipart 仍 Future

### Out of Scope

- WebSocket / 消息队列 / SOAP —— 仍聚焦 REST/HTTP
- 认证 / 加密 / 签名校验 —— auth header 仅作匹配维度；管理面登录后续里程碑
- Webhook 主动回调 —— Future NOTIF-01
- 直接嵌入 MockServer/WireMock —— 自研引擎保持演进自由
- 未沙箱脚本 —— 共享服务器等同 RCE 风险
- 实时多人协同编辑 —— 用持久化 + 导入导出替代
- Try-match「面板内真发」到 mock 平面 —— v2.2 仅粘贴/日志回放
- Multipart / 非 JSON body 匹配扩展 —— MATCH-F04 仍 Future
- 强制 Flyway 改写历史 `JSON_PATH` —— 兼容保留 + 可选 UI 转换（已交付）
- Podman 本地镜像构建 / IMEX multi-sibling MERGE UX —— OPS-F01 / IMEX-F01 结转
- OpenAPI → JSON_ASSERT 草稿 —— MATCH-F05 仍 Future

## Context

**Shipped v1.0 (2026-07-01):** 7 phases, 39 plans, ~13k LOC (Java + TS/TSX), 138 commits over 12 days.

**Shipped v2.0 (2026-07-29):** 7 phase units (8–12 + 12.1/12.2), 39 plans, 208 commits since v1.0, ~+39k/−0.3k LOC across 411 files.

**Shipped v2.1 (2026-07-30):** 4 phases (13–16), 16 plans, verified_closeout; matching UX + JSON body asserts.

**Stack:** JDK 21, Spring Boot 4.1, Spring MVC + virtual threads, JPA/H2 + PostgreSQL profile, Flyway, Handlebars, GraalJS, React 19 + Ant Design 6 + Vite 8, Vitest + Playwright.

**Architecture:** 双端口隔离（admin / mock），不可变 `RoutingTable` 快照，GraalJS 沙箱脚本 bulkhead，异步故障调度，版本化 IMEX + OpenAPI import → 单次 `RouteRegistry.rebuild`；`JSON_ASSERT` 与 legacy `JSON_PATH` 并存。

## Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x
- **Engine**: 自研 Mock 引擎，借鉴 WireMock/Mockoon
- **Storage**: H2 本地默认；PostgreSQL 生产可切换（已交付）
- **Deployment**: 服务器部署 + DB 共享配置
- **Scope**: REST/HTTP（v1–v2.2）；Matching Studio 编辑/调试体验，非新协议面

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
| v2.1 = structured body asserts + MatchingRuleFields polish | 比整抽屉重做 / try-match 更快交付可读可配 | ✓ Good — shipped |
| Legacy `JSON_PATH` keep + convert→`NOT_EMPTY` | 无强制迁移；旧配置继续命中 | ✓ Good — ASSERT-04 + BODY-03 |
| `REGEX` assert = find (partial) | 与常见「包含匹配」预期一致；help 写明 | ✓ Good — ASSERT-01 + HELP-02 |
| Multi-assert = AND | 与 Query/Header 列表语义一致 | ✓ Good — ASSERT-01 |
| Op matrix frozen Phase 13 = HELP source of truth | UI/help 不得漂移引擎语义 | ✓ Good — Phase 14 |
| schemaVersion 1 additive; unknown BodyMatchType fail-loud | 旧 runtime 不得静默丢弃 JSON_ASSERT | ✓ Good — COMPAT-01 |
| v2.2 = Drawer IA → try-match → OR asserts | 编辑面与试匹配耦合；引擎 OR 后置；不做 multipart/真发 | ⏳ Active |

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
*Last updated: 2026-07-30 — started milestone v2.2 Matching Studio*
