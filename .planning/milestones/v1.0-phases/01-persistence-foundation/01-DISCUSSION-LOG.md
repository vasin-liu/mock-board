# Phase 1: 持久化地基与工程骨架 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-20
**Phase:** 1-持久化地基与工程骨架
**Areas discussed:** 配置存储模型, 仓库/构建结构, 端口隔离, PG 验证时机, 管理 API 风格, 测试/自动化框架, 审计/版本字段, 数据文件与种子, 运行时与容器, 项目坐标

---

## 配置存储模型

| Option | Description | Selected |
|--------|-------------|----------|
| JSON 文档列 | 聚合根存 JSON,Hibernate @JdbcTypeCode(SqlTypes.JSON),灵活、演进快、H2↔PG 友好 | ✓ |
| 规范化关系表 | 每维度独立表,查询强但 schema 重、迁移多 | |
| 混合 | 检索字段建列索引,复杂规则/响应存 JSON 列 | |

**User's choice:** JSON 文档列
**Notes:** 优先迁移友好与演进灵活性。

---

## 仓库/构建结构

| Option | Description | Selected |
|--------|-------------|----------|
| Monorepo + SPA 打进 jar | 前端构建产物入 static/,单一可部署件,部署最简 | ✓ |
| 前后端完全分离 | 两套构建与部署(如 Nginx 托前端) | |
| 你定 | — | |

**User's choice:** Monorepo + SPA 打进 jar
**Notes:** 契合团队共享访问诉求。

---

## 端口隔离

| Option | Description | Selected |
|--------|-------------|----------|
| Phase1 预留双连接器 | 管理面 server.port + Mock 分发第二端口,地基定下不返工 | ✓ |
| Phase2 再加 | 实现 dispatch 时再做 | |
| 单端口 + /__admin 保留 | 单端口,保留前缀不可被 Mock 占用 | |

**User's choice:** Phase1 预留双连接器

---

## PG 验证时机

| Option | Description | Selected |
|--------|-------------|----------|
| Phase1 就建 | 存储抽象从一开始就在真实 PG(Testcontainers)验证 | ✓ |
| 推迟 | 接近切换 PG 时再做 | |

**User's choice:** Phase1 就建

---

## 管理 API 风格

| Option | Description | Selected |
|--------|-------------|----------|
| /api + ProblemDetail + Swagger | 标准前缀、RFC7807 错误、内置 OpenAPI | ✓ |
| /api + ProblemDetail,暂不上 Swagger | — | |
| 自定义 | — | |

**User's choice:** /api + ProblemDetail + Swagger/OpenAPI

---

## 测试/自动化框架

| Option | Description | Selected |
|--------|-------------|----------|
| 全栈 | 后端 JUnit5 + MockMvc/RestAssured;前端 Vitest;Playwright E2E 打通建→调用→断言 | ✓ |
| 仅后端 | JUnit5+RestAssured,E2E/Playwright 推后 | |
| 你定 | — | |

**User's choice:** 全栈(含 Playwright E2E)
**Notes:** 用户主动点名 E2E / Playwright / 自动化框架,要求测试地基 Phase1 即到位。

---

## 审计/版本字段

| Option | Description | Selected |
|--------|-------------|----------|
| 完整审计 | @Version + createdAt/updatedAt + updatedBy | ✓ |
| 仅版本 | @Version + 时间戳,暂不记 updatedBy | |
| 都不加 | 需要时再补 | |

**User's choice:** 完整审计
**Notes:** updatedBy 暂为占位/系统值(v1 无用户体系)。

---

## 数据文件与种子

| Option | Description | Selected |
|--------|-------------|----------|
| 可配置 + 种子 | 路径可配置(默认 ./data)+ Flyway 种入 1 个示例 Mock | ✓ |
| 仅可配置 | 路径可配置,不内置示例 | |
| 默认即可 | 默认路径,无需示例 | |

**User's choice:** 可配置路径 + 内置示例 Mock

---

## 运行时与容器

| Option | Description | Selected |
|--------|-------------|----------|
| GraalVM + Docker | GraalVM-for-JDK21 运行时(为脚本铺路)+ Phase1 出 Dockerfile | ✓ |
| OpenJDK + Docker | 标准 OpenJDK21 + Dockerfile,脚本阶段再换 GraalVM | |
| OpenJDK,不出 Docker | — | |

**User's choice:** GraalVM-for-JDK21 + Phase1 Dockerfile

---

## 项目坐标

| Option | Description | Selected |
|--------|-------------|----------|
| 默认坐标 | groupId=com.mockboard, artifactId=mock-board, 包=com.mockboard, 应用名=mock-board | ✓ |
| 自定义 | — | |

**User's choice:** 默认坐标

---

## Claude's Discretion

- Maven 模块拆分粒度、Flyway 迁移命名/基线、Actuator 端点集合、虚拟线程开关配置项、双连接器具体实现方式——交由 research/planning 在上述决策约束下决定。

## Deferred Ideas

- 用户体系 / 认证(updatedBy 真实来源)— v2
- 脚本化响应 GraalJS 沙箱 — v1.x(DYN-03/04)
- PostgreSQL 正式切换 — 抽象与 CI 就绪后按需进行
