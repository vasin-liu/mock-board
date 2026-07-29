# Phase 8: PostgreSQL 生产数据库 - Context

**Gathered:** 2026-07-01
**Status:** Ready for planning

<domain>
## Phase Boundary

团队可通过配置将 mock-board 部署到 PostgreSQL：H2 与 PG 可切换、全部 Flyway 迁移在真实 PG 上验证、Actuator 反映数据库健康状态、提供部署文档与示例配置。本地开发默认仍为 H2，无破坏性变更。

覆盖需求：**DATA-04**（配置切换）、**DATA-05**（Flyway + Testcontainers PG）、**DATA-06**（连接/健康检查文档与 `application-postgres.yml`）、**DATA-07**（H2 本地默认；PG 切换后数据策略）。

**不在本阶段:** GraalJS 脚本、扩展故障、配置导入导出工具、OpenAPI 导入、H2→PG 自动化数据迁移工具（bulk 迁移留给 Phase 11 IMEX）。

</domain>

<decisions>
## Implementation Decisions

### Profile 切换模型
- **D-01:** 使用命名 Spring profile **`postgres`**，加载 `application-postgres.yml`；未设置 profile 时行为与 today 一致（H2）。
- **D-02:** **无 profile = H2 默认**——现有 dev 脚本与 `./data/` 工作流零变更；仅显式 `SPRING_PROFILES_ACTIVE=postgres` 时走 PostgreSQL。
- **D-03:** 更新 **`scripts/start-dev.ps1`**，增加可选 **`-Postgres`** 参数，设置 `SPRING_PROFILES_ACTIVE=postgres`，便于本地对 PG 联调（非仅生产文档）。

### H2 → PostgreSQL 数据策略（DATA-07）
- **D-04:** 官方支持的迁移路径为 **重新配置 + 从零开始**——切换 profile、空 PG 库由 Flyway 建表、团队在 UI 重建 Mock 配置；本阶段不交付自动化数据迁移工具。
- **D-05:** 文档提供 **简短章节**「在 PG 上从零开始」：设置 profile → 验证 health → 重建端点；不单独写长篇 runbook。
- **D-06:** 切换至 PG 时 **H2 文件库不受影响**（`./data/` 保留）；可随时退回无 profile 的 H2 开发。
- **D-07:** 文档 **注明 Phase 11 IMEX** 将支持 export/import 做 bulk 配置迁移——本阶段仅 pointer，不实现。

### PostgreSQL 测试覆盖（DATA-05）
- **D-08:** 扩展 **`MigrationPostgresIT`**，断言 **V1–V3** 全部 Flyway 迁移在真实 PostgreSQL 上成功应用（非仅 V1）。
- **D-09:** 新增 **PG smoke 集成测试**：应用启动 → admin API 创建端点 → mock 平面 dispatch 命中（一条端到端烟囱）。
- **D-10:** **`mvn verify` 为合并闸门**——PG 集成测试与现有 CI/`build.ps1` 一致，必须绿；不拆独立 CI job，不设本地可选跳过。
- **D-11:** Testcontainers 镜像保持 **`postgres:16-alpine`**，与 v1 `MigrationPostgresIT` 一致。

### 部署打包
- **D-12:** 交付 **`docker-compose.yml`**（app + postgres）作为团队共享部署参考；PG 数据使用 **named Docker volume**（`docker compose down` 后数据保留）。
- **D-13:** **双模式 Dockerfile**——默认仍支持 H2 `/data` volume；compose 通过 `postgres` profile + 外部 datasource 覆盖为 PG 生产路径。
- **D-14:** 部署文档置于 **`docs/DEPLOY.md`**（H2 vs PG 分节）；README 可链到该文档。

### 连接配置与健康检查（DATA-06）
- **D-15:** **`application-postgres.yml`** 使用 **`${ENV}` 占位符**定义 datasource；文档附 env var 对照表。
- **D-16:** 环境变量采用 **Spring Boot 标准名**：`SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`；compose 与文档以此为准。
- **D-17:** 健康检查使用 **标准 Actuator** `/actuator/health`，反映数据库 **UP/DOWN**（默认 detail 行为，不新增自定义 indicator）。
- **D-18:** **SSL/TLS** 仅在文档中说明 JDBC URL 参数（如 `?sslmode=require`），面向托管云 PG；本阶段无额外 profile 或代码。

### Claude's Discretion
- `application-postgres.yml` 内 HikariCP 池默认值、`spring.flyway.placeholders.jsonFormat` 在 PG profile 下的覆盖方式、PG smoke IT 的具体测试类命名与基类抽取、compose 中 app 镜像构建 vs 本地 jar 挂载、DEPLOY.md 章节结构——在以上决策约束下由 research/planning 决定。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 核心价值、H2→PG 存储抽象约束、技术栈
- `.planning/REQUIREMENTS.md` — DATA-04 / DATA-05 / DATA-06 / DATA-07 定义
- `.planning/ROADMAP.md` §Phase 8 — 目标与五条成功标准

### v1 持久化地基（可移植性决策）
- `.planning/milestones/v1.0-phases/01-persistence-foundation/01-CONTEXT.md` — D-05 Testcontainers PG、D-09 MOCKBOARD_DATA_DIR、JSON 列模型
- `.planning/milestones/v1.0-phases/01-persistence-foundation/01-RESEARCH.md` — H2↔PG Pitfall 2（jsonb 域别名）、`jsonFormat` Flyway placeholder、单套迁移脚本原则

### 现有实现
- `src/main/resources/application.yml` — 当前 H2 默认 datasource、Flyway、`jsonFormat: "FORMAT JSON"`
- `src/main/resources/db/migration/V1__init.sql` — 基线 schema
- `src/main/resources/db/migration/V2__phase3_schema.sql` — Phase 3 schema
- `src/main/resources/db/migration/V3__request_log.sql` — 调用日志表
- `src/test/java/com/mockboard/MigrationPostgresIT.java` — 现有 PG 迁移 IT（待扩展至 V1–V3）
- `src/main/java/com/mockboard/repository/MockEndpointRepository.java` — 存储缝，切换应无 call-site 变更
- `Dockerfile` — 当前 H2 `/data` volume 单 jar 镜像
- `scripts/start-dev.ps1` — 待加 `-Postgres` 开关

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`MigrationPostgresIT`**: 已有 `@ServiceConnection PostgreSQLContainer`、`jsonFormat` placeholder 覆盖模式；扩展 V1–V3 断言与 smoke IT 可复用同一 Testcontainers 模式。
- **`application.yml`**: H2 datasource、Flyway locations、`jsonFormat` placeholder 已就位；`postgres` profile YAML 仅需覆盖 datasource + flyway placeholders + 去掉 H2 driver。
- **`MockEndpointRepository` + JPA**: DATA-04「无需改代码」——切换完全在配置层。
- **`Dockerfile` + `MOCKBOARD_DATA_DIR`**: H2 路径可保留为无 profile 默认；compose 用 env/profile 覆盖。

### Established Patterns
- **单套 Flyway 脚本跨 H2/PG**（v1 Pitfall 2）：PG profile 必须设 `spring.flyway.placeholders.jsonFormat=""`。
- **`*IT` → Failsafe / `mvn verify`**：新 PG 测试继续 `*IT` 命名。
- **Actuator `health,info` only**（ASVS）：不扩大暴露面。
- **Dev 端口 18080/18081/15173**（STATE.md）：compose 与文档应与此一致或说明覆盖方式。

### Integration Points
- **新增 `application-postgres.yml`** — Spring profile `postgres` 入口。
- **`scripts/start-dev.ps1`** — `-Postgres` 分支。
- **`docker-compose.yml`** — app service env + postgres service + named volume。
- **`docs/DEPLOY.md`** — PG 连接、profile 激活、健康检查、SSL URL 示例、IMEX 延期说明。

</code_context>

<specifics>
## Specific Ideas

- Profile 名与文件名对齐：`postgres` + `application-postgres.yml`（与 ROADMAP 示例一致）。
- 团队部署首选路径：**docker-compose up**（app + PG，named volume）。
- 本地快速试 PG：**`./scripts/start-dev.ps1 -Postgres`**（需本机或 compose 提供 PG 实例——具体 wiring 由 planning 定）。

</specifics>

<deferred>
## Deferred Ideas

- **Bulk H2→PG 配置数据迁移** — Phase 11 IMEX（export/import JSON）；本阶段文档 pointer only（D-07）。
- **全量 `*IT` 套件跑 PG** — 仅 migration IT + smoke IT；其余 IT 继续 H2。
- **独立 `application-postgres-ssl.yml` profile** — SSL 仅文档 JDBC 参数（D-18）。
- **postgres:17 或多版本矩阵** — 保持 16-alpine。

</deferred>

---

*Phase: 8-PostgreSQL 生产数据库*
*Context gathered: 2026-07-01*
