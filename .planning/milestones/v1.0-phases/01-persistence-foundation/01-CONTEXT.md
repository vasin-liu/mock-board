# Phase 1: 持久化地基与工程骨架 - Context

**Gathered:** 2026-06-20
**Status:** Ready for planning

<domain>
## Phase Boundary

建立 JDK 21 + Spring Boot 4.1 工程骨架与持久化地基:Mock 配置实体经存储抽象(JPA/Repository + Flyway)写入 H2(文件模式,MODE=PostgreSQL),重启后保留,并可被团队通过同一后端共享访问。覆盖需求 DATA-01 / DATA-02 / DATA-03。

**不在本阶段:** 匹配引擎、catch-all 分发、UI 建接口/调用闭环(Phase 2+)、模板/故障/日志(Phase 5-7)。本阶段只交付"地基"——可启动、可持久化、可在 H2 与真实 PG 上验证迁移、团队可共享访问。

</domain>

<decisions>
## Implementation Decisions

### 配置存储模型
- **D-01:** Mock 配置聚合根以 **JSON 文档列**持久化——Hibernate `@JdbcTypeCode(SqlTypes.JSON)`,复杂结构(匹配规则、响应分支、header、故障配置)存入 JSON 列,便于 H2↔PostgreSQL 平滑迁移与后续无痛演进。
- **D-02:** 实体设计需考虑后续阶段会向该聚合追加匹配规则/多分支/模板/故障字段——JSON 列承载这些可变结构,顶层保留稳定的检索/标识字段。

### 仓库与构建结构
- **D-03:** 采用 **Monorepo**;前端 `mock-board-ui` 构建产物输出到后端 `src/main/resources/static/`,打成**单一可部署 jar**,部署最简、利于团队共享访问。

### 端口隔离地基
- **D-04:** **Phase 1 即预留双连接器**:管理面(UI + 管理 API)走 `server.port`,Mock 分发面占用独立第二端口。地基在骨架阶段定下,Phase 2 实现 catch-all 时不返工。

### PostgreSQL 验证时机
- **D-05:** **Phase 1 即引入 Testcontainers-PostgreSQL CI**:Flyway 迁移与存储抽象从一开始就在真实 PG 上验证,提前消除 H2↔PG 可移植性风险。

### 管理 API 风格
- **D-06:** 管理 API 前缀 `/api`;错误响应统一用 **ProblemDetail(RFC 7807)**;内置 **Swagger/OpenAPI** 文档。

### 测试与自动化框架
- **D-07:** 后端 **JUnit 5 + MockMvc/RestAssured**;前端 **Vitest**;**Playwright** 做 E2E,目标打通"建接口 → 调用 → 断言"的端到端链路(链路在 Phase 2 才完整,Phase 1 先搭好框架与 CI 钩子)。

### 审计与版本字段
- **D-08:** 数据模型 Phase 1 即预置 **`@Version`(乐观锁)+ `createdAt` / `updatedAt` + `updatedBy`**,为后续快照版本(LIVE-02)与团队并发编辑铺路。`updatedBy` 暂存占位/系统值(v1 无用户体系)。

### 数据文件与种子数据
- **D-09:** H2 数据文件路径**可通过配置/环境变量覆盖**(默认 `./data`);Flyway **种入 1 个示例 Mock** 便于上手验证。

### 运行时与容器
- **D-10:** 运行时选 **GraalVM-for-JDK 21**(为 v1.x 脚本引擎铺路);**Phase 1 即产出 Dockerfile**,便于服务器部署与团队共享。

### 项目坐标
- **D-11:** `groupId=com.mockboard`,`artifactId=mock-board`,基础包 `com.mockboard`,应用名 `mock-board`。

### Claude's Discretion
- Maven 模块拆分粒度、Flyway 迁移文件命名/基线、Actuator 暴露端点集合、虚拟线程开关的具体配置项、双连接器的具体实现方式(Tomcat 额外 Connector vs 独立 context)等技术细节,由 research/planning 决定,遵循上述决策约束。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 项目目的、核心价值"配置即生效"、约束(JDK21/Spring Boot 4.x、自研引擎、H2→PG 路径)与关键决策
- `.planning/REQUIREMENTS.md` — DATA-01/02/03 定义及 v1 范围边界
- `.planning/ROADMAP.md` §Phase 1 — 目标与四条成功标准

### 研究产出
- `.planning/research/STACK.md` — 技术栈(Spring Boot 4.1.0、JDK21、H2 MODE=PostgreSQL、React/Vite、GraalVM)版本与理由
- `.planning/research/ARCHITECTURE.md` — 两平面隔离(双端口)、不可变快照路由、存储抽象、项目结构建议
- `.planning/research/PITFALLS.md` — H2↔PG 可移植性陷阱、双端口隔离、相关防护策略
- `.planning/research/FEATURES.md` — MVP 定义与差异化能力背景

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- 全新工程(仅 `README.md` 与 `.planning/`),无既有代码可复用——本阶段从零搭建骨架。

### Established Patterns
- 尚无代码模式;本阶段确立的存储抽象、双连接器、JSON 列、审计字段将成为后续所有阶段的基线模式。

### Integration Points
- 后端 `static/` 承载前端构建产物(D-03);管理面/分发面双连接器(D-04)是 Phase 2 catch-all 分发器的挂载点;存储抽象(JPA Repository)是 Phase 2+ 所有 CRUD 的写入口。

</code_context>

<specifics>
## Specific Ideas

- 用户在讨论中主动点名 **E2E / Playwright / 自动化框架**,明确希望测试地基从 Phase 1 起就到位(见 D-07)。
- 团队共享访问是硬性诉求:单一 jar + Dockerfile + 可配置数据文件路径共同支撑"部署后浏览器即可共享同一套配置"。

</specifics>

<deferred>
## Deferred Ideas

- 用户体系 / 认证(`updatedBy` 真实来源)— v2 认证加密阶段
- 脚本化响应(GraalJS 沙箱)— v1.x(DYN-03/04),GraalVM 运行时已为其铺路
- PostgreSQL 正式切换 — 存储抽象与 CI 已就绪,切换本身留待需要时

None beyond the above — discussion stayed within phase scope.

</deferred>

---

*Phase: 1-持久化地基与工程骨架*
*Context gathered: 2026-06-20*
