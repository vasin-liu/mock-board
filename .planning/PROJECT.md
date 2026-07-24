# mock-board(第三方接口模拟与响应服务)

## What This Is

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 UI 配置 REST/HTTP 接口：按 method、path、query、header、body 多维匹配，在多个响应分支间确定性命中，返回静态或 Handlebars 模板动态响应，并可注入延迟与错误。配置持久化到 H2 数据库供团队共享，保存后即时生效无需重启。v1.0 已交付调用日志与命中归因，便于联调排障。

## Core Value

打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠，其它一切都围绕它展开。

## Current Milestone: v2.0 Production Power & Extensibility

**Goal:** Take mock-board from MVP to a team-ready platform — scriptable responses, portable configs, production database, richer fault simulation, and OpenAPI-driven onboarding.

**Target features:**
- GraalJS scripting — sandboxed JS dynamic responses alongside Handlebars (DYN-03/04)
- Import/export — JSON config backup, share, and migrate between environments (IMEX-01)
- PostgreSQL — production DB switch from H2 with validated storage abstraction (DATA-04)
- Extended faults — timeout, connection reset, malformed responses (FAULT-04)
- OpenAPI import — bulk-generate mock endpoints from OpenAPI spec (OAS-01)

## Requirements

### Validated

- ✓ UI 新建 / 编辑 / 删除 Mock 接口（method + path）—— v1.0 (Phase 2, 4)
- ✓ 列表浏览与搜索 Mock 接口 —— v1.0 (Phase 2)
- ✓ 多维度请求匹配（path/query/header/body + 优先级）—— v1.0 (Phase 3)
- ✓ 多响应分支按命中返回（状态码 / header / 体）—— v1.0 (Phase 4)
- ✓ 静态响应体（JSON / text 等）—— v1.0 (Phase 2)
- ✓ Handlebars 模板动态响应 + Faker 假数据 —— v1.0 (Phase 5)
- ✓ 故障注入：延迟与自定义错误，异步不阻塞 —— v1.0 (Phase 6)
- ✓ 配置持久化 H2 + JPA/Flyway 抽象，PostgreSQL 验证 —— v1.0 (Phase 1)
- ✓ 保存即生效 + 并发安全快照切换 —— v1.0 (Phase 2–4)
- ✓ 调用日志与命中归因 UI —— v1.0 (Phase 7)
- ✓ 配置导入导出（版本化 JSON、合并/替换、冲突预览）—— v2.0 (Phase 11): Validated in Phase 11: config-import-export
- ✓ OpenAPI 3.x 批量导入（预览勾选、SKIP/OVERWRITE、即时生效）—— v2.0 (Phase 12): Validated in Phase 12: openapi

### Active

(v2.0 phases 8–12 complete — see `.planning/REQUIREMENTS.md`; ready for milestone close)

### Out of Scope

- WebSocket / 消息队列 / SOAP —— v1 先把 REST/HTTP 做透
- 认证 / 加密 / 签名校验 —— v1 将 auth header 仅作匹配维度
- Webhook 主动回调 —— v2 再做
- 直接嵌入 MockServer/WireMock —— 自研引擎保持演进自由
- 未沙箱脚本 —— 共享服务器等同 RCE 风险
- 实时多人协同编辑 —— 用持久化 + 乐观锁替代

## Context

**Shipped v1.0 (2026-07-01):** 7 phases, 39 plans, ~13k LOC (Java + TS/TSX), 138 commits over 12 days.

**Stack:** JDK 21, Spring Boot 4.1, Spring MVC + virtual threads, JPA/H2 (PostgreSQL compat mode), Flyway, Handlebars, React 19 + Ant Design 6 + Vite 8, Vitest + Playwright.

**Architecture:** 双端口隔离（admin `server.port` / mock `mock.port`），不可变 `RoutingTable` 快照 + 两阶段分支选择，异步故障调度与有界调用日志。

**Milestone:** v2.0 execution complete (Phases 8–12) — PostgreSQL, GraalJS, extended faults, import/export, OpenAPI bulk import. Phase 12 complete — OpenAPI 批量导入.

**Deferred:** Podman 本地镜像构建待网络稳定后重试（Phase 1 Dockerfile）。

## Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x
- **Engine**: 自研 Mock 引擎，借鉴 WireMock/Mockoon
- **Storage**: H2 v1，存储抽象预留 PostgreSQL
- **Deployment**: 服务器部署 + DB 共享配置
- **Scope**: v1 REST/HTTP only（已交付）

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| 自研 Mock 引擎，不嵌入 WireMock | 避免第三方数据模型约束 UI/DB 演进 | ✓ Good — 7 阶段顺利扩展 |
| v1 聚焦 REST/HTTP | 收敛范围，做透核心链路 | ✓ Good — MVP 按期交付 |
| 模板优先，脚本后置 v1.x | 降门槛，复杂场景留 GraalJS | ✓ Good — Handlebars 已上线 |
| H2 + 存储抽象 | 免安装起步，Testcontainers 验证 PG | ✓ Good — Flyway 双库通过 |
| 双端口平面隔离 | 管理面不被 mock 路径吞掉 | ✓ Good — D-03/D-04 稳定 |
| 异步延迟 bulkhead | JDK 21 虚拟线程下避免载体饥饿 | ✓ Good — Phase 6 验证通过 |

## Evolution

This document evolves at phase transitions and milestone boundaries.

---
*Last updated: 2026-07-24 — Phase 12 OpenAPI complete; v2.0 phases 8–12 done*
