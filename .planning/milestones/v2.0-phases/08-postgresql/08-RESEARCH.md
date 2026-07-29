# Phase 8: PostgreSQL 生产数据库 - Research

**Researched:** 2026-07-02
**Domain:** Spring Boot 4.1 profile-based H2↔PostgreSQL switching, Flyway cross-DB migrations, Testcontainers PG IT, docker-compose team deploy
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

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

### Deferred Ideas (OUT OF SCOPE)
- **Bulk H2→PG 配置数据迁移** — Phase 11 IMEX（export/import JSON）；本阶段文档 pointer only（D-07）。
- **全量 `*IT` 套件跑 PG** — 仅 migration IT + smoke IT；其余 IT 继续 H2。
- **独立 `application-postgres-ssl.yml` profile** — SSL 仅文档 JDBC 参数（D-18）。
- **postgres:17 或多版本矩阵** — 保持 16-alpine。
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| DATA-04 | 应用可通过配置切换 H2 与 PostgreSQL，无需改代码 | `postgres` profile + `application-postgres.yml` 覆盖 datasource/driver；`MockEndpointRepository` 等 call-site 不变；见 §Architecture Patterns Pattern 1、§Code Examples |
| DATA-05 | 全部 Flyway 迁移在 PostgreSQL 上通过（含 Testcontainers 集成测试） | 扩展 `MigrationPostgresIT` 断言 V1–V3 schema；新增 PG smoke IT；`@ServiceConnection` + `jsonFormat: ""`；`mvn verify` 闸门；见 §Validation Architecture |
| DATA-06 | 提供 PostgreSQL 连接与健康检查文档及示例配置 | `application-postgres.yml` + `docs/DEPLOY.md` env 对照表；标准 Actuator `DataSourceHealthIndicator`；见 §Code Examples、§Security Domain |
| DATA-07 | H2 仍可作为本地开发默认；切换 PG 后现有 v1 配置数据可迁移或重新导入 | 无 profile = H2 不变；PG 路径 = Flyway 空库 + UI 重建；H2 `./data/` 保留；Phase 11 IMEX pointer；见 §Runtime State Inventory |
</phase_requirements>

## Summary

Phase 8 是 v2.0 的「生产就绪」地基：在 v1 已铺好的存储抽象（JPA Repository 缝、单套 Flyway V1–V3、`MigrationPostgresIT` 雏形）之上，交付**配置层** H2↔PostgreSQL 切换、真实 PG 上的迁移与烟囱验证、以及团队可复制的 docker-compose 部署参考。本阶段**不改业务代码**——切换完全由 Spring profile + YAML + 环境变量完成；v1 Phase 1 已验证的跨库模式（`jsonb` 列 + H2 `INIT` 域别名 + Flyway `jsonFormat` placeholder）直接复用，PG profile 只需将 placeholder 设为 `""` 并换 PostgreSQL driver/URL。

研究确认 Spring Boot 4.1 的 profile 机制（`application-{profile}.yml` 覆盖基线 `application.yml`）与 relaxed binding 环境变量（`SPRING_DATASOURCE_*`）是 DATA-04/DATA-06 的标准解法 `[CITED: docs.spring.io/spring-boot/4.0/reference/features/external-config.html]`。Testcontainers `@ServiceConnection`（Boot 3.1+ 沿用至 Boot 4）继续作为 PG IT 的 datasource 注入方式，Flyway 在测试启动时自动对容器 PG 跑同一套迁移 `[CITED: testcontainers.com/guides/working-with-jooq-flyway-using-testcontainers]`。Actuator 内置 `DataSourceHealthIndicator` 在 PG profile 下无需额外代码即可反映 DB UP/DOWN `[CITED: docs.spring.io/spring-boot/4.0/reference/actuator/endpoints.html]`。

**Primary recommendation:** 新增 `application-postgres.yml`（PG datasource + `spring.flyway.placeholders.jsonFormat: ""`）→ 扩展 `MigrationPostgresIT` 对 V1–V3 表/索引做 schema 断言 + JSON 往返 → 新增 `PostgresSmokeIT`（`@ServiceConnection` + admin POST + mock GET）→ 交付 `docker-compose.yml`（`postgres:16-alpine` named volume + app `SPRING_PROFILES_ACTIVE=postgres`）→ `docs/DEPLOY.md` + `start-dev.ps1 -Postgres`；全量 `./build.ps1 verify` 绿。

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| H2↔PG 配置切换 (DATA-04) | API / Backend | — | Spring profile + `application-postgres.yml`；无 Repository 变更 |
| Flyway 跨库迁移 (DATA-05) | Database / Storage | API / Backend | 单套 `db/migration/V1–V3`；Flyway 在应用启动时执行 |
| PG 集成测试 (DATA-05) | API / Backend | Database / Storage | Testcontainers 在 `*IT`/Failsafe 层验证真实 PG |
| 连接/健康文档 (DATA-06) | API / Backend | — | YAML 示例 + DEPLOY.md；Actuator 暴露 DB 健康 |
| 团队部署 (DATA-06) | API / Backend | Database / Storage | docker-compose 编排 app + postgres；named volume 持久化 |
| H2 本地默认 (DATA-07) | Database / Storage | — | 无 profile 时 `application.yml` H2 路径不变 |
| PG 数据策略 (DATA-07) | Database / Storage | — | 空 PG + Flyway + UI 重建；非代码迁移 |

## Project Constraints (from .cursor/rules/)

- **automated-testing.mdc:** 本阶段新增/扩展的 PG 行为（profile 切换、smoke 烟囱）必须在同一变更中包含自动化测试；后端 IT 用 `*IT.java` + Failsafe/`mvn verify`。
- **GSD workflow:** 规划产物供 `/gsd-plan-phase` 消费；实现阶段走 GSD execute。

## Standard Stack

> 本阶段**不引入新 Maven 依赖**——全部使用 Boot 4.1.0 BOM 已有组件。版本由 `pom.xml` parent 解析。

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Spring Boot | 4.1.0 | Profile、Datasource 自动配置、Actuator | 项目基线 `[VERIFIED: pom.xml parent]` |
| PostgreSQL JDBC (`org.postgresql:postgresql`) | BOM 管理 | PG 生产/测试连接 | 已在 pom test/runtime scope `[VERIFIED: pom.xml]` |
| Flyway (`flyway-core` + `flyway-database-postgresql`) | 11.x BOM | V1–V3 迁移双库 | Phase 1 已引入 `[VERIFIED: pom.xml]` |
| H2 Database | 2.3.x BOM | 无 profile 本地默认 | 行为不变 `[VERIFIED: application.yml]` |
| Testcontainers (`spring-boot-testcontainers` + `testcontainers-postgresql`) | 2.0.5 BOM | PG IT (DATA-05) | `MigrationPostgresIT` 已用 `[VERIFIED: MigrationPostgresIT.java]` |
| Spring Boot Actuator | BOM | `/actuator/health` DB 状态 (DATA-06) | `DataSourceHealthIndicator` 内置 `[CITED: Spring Boot actuator docs]` |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| HikariCP (via `spring-boot-starter-data-jpa`) | BOM | PG 连接池 | `application-postgres.yml` 可选显式 tuning（Discretion） |
| Docker Compose file format | v2/v3 (compose spec) | 团队 app+PG 参考部署 (D-12) | 根目录 `docker-compose.yml` |
| `postgres:16-alpine` | 16.x | compose + Testcontainers 镜像 (D-11) | 与现有 IT 一致 |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| 显式 `application-postgres.yml` + env vars (D-01/D-16 已锁) | `spring-boot-docker-compose` 自动 `compose up` + ServiceConnection 标签 | Boot 3.1+ 支持自动 compose，但 CONTEXT 锁定显式 env/profile 与独立 compose 参考文件；不采用自动 compose 依赖 |
| 两套 Flyway 脚本 (H2/PG) | 单套 + placeholders (v1 已验证) | 脚本漂移风险；违反 Phase 1 决策 |
| Liquibase | Flyway | 项目已全量 Flyway；不换 |
| `postgres:17` | `postgres:16-alpine` | CONTEXT deferred；保持 16 |

**Installation:** 无新依赖。若 planner 误加包，必须先过 Maven Central 合法性核对。

## Package Legitimacy Audit

> 本阶段**不安装新外部包**。现有依赖均为 Spring/Testcontainers/Flyway 官方坐标（Maven Central，Boot BOM 管理）。

| Package | Registry | Verdict | Disposition |
|---------|----------|---------|-------------|
| (none new) | — | — | N/A — BOM-only phase |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
                    ┌─────────────────────────────────────────────────────────┐
                    │              mock-board (Spring Boot 4.1)                │
                    │                                                          │
  [团队浏览器] ──────▶│  Admin :8080/18080  │  Mock plane :8081/18081          │
                    │       │                    │                               │
                    │       ▼                    ▼                               │
                    │  /api/**  admin API    catch-all dispatch                  │
                    │  /actuator/health ──▶ DataSourceHealthIndicator            │
                    │       │                                                    │
                    │       ▼                                                    │
                    │  MockEndpointRepository (unchanged — DATA-04)              │
                    │       │                                                    │
                    │       ▼                                                    │
                    │  Flyway V1–V3 (single script set)                          │
                    └───────┬──────────────────────────────┬────────────────────┘
                            │                              │
              no profile    │                              │ SPRING_PROFILES_ACTIVE=postgres
              (default)     │                              │ + SPRING_DATASOURCE_*
                            ▼                              ▼
              ┌─────────────────────────┐    ┌──────────────────────────────┐
              │ H2 file ./data/mockboard │    │ PostgreSQL (compose / cloud)  │
              │ MODE=PostgreSQL          │    │ jsonb native, jsonFormat=""   │
              │ INIT JSONB domain        │    │ named volume (compose)        │
              └─────────────────────────┘    └──────────────────────────────┘

  CI / verify:  Testcontainers postgres:16-alpine ──@ServiceConnection──▶ same Flyway path
```

### Recommended Project Structure (Phase 8 additions)

```
mock-board/
├── src/main/resources/
│   ├── application.yml              # H2 default (unchanged behavior)
│   └── application-postgres.yml     # NEW — PG datasource + flyway jsonFormat override
├── src/test/java/com/mockboard/
│   ├── MigrationPostgresIT.java     # EXTEND — V1–V3 schema assertions
│   └── PostgresSmokeIT.java         # NEW — admin create + mock dispatch on real PG
├── docker-compose.yml               # NEW — app + postgres, named volume
├── Dockerfile                       # EXTEND — dual-mode (H2 default; compose overrides)
├── docs/DEPLOY.md                   # NEW — H2 vs PG, env table, SSL note, IMEX pointer
└── scripts/start-dev.ps1            # EXTEND — -Postgres switch
```

### Pattern 1: Profile-Specific Datasource Override (DATA-04)
**What:** `application-postgres.yml` 在 `postgres` profile 激活时覆盖 `spring.datasource.*` 与 Flyway placeholder；基线 `application.yml` 保留 H2。
**When to use:** 所有 PG 运行时（compose、云部署、`-Postgres` 本地联调）。
**Example:**
```yaml
# Source: Spring Boot 4 external config — application-{profile}.yml
# src/main/resources/application-postgres.yml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/mockboard}
    username: ${SPRING_DATASOURCE_USERNAME:mockboard}
    password: ${SPRING_DATASOURCE_PASSWORD:mockboard}
    driver-class-name: org.postgresql.Driver
  flyway:
    placeholders:
      jsonFormat: ""   # PG rejects H2's FORMAT JSON clause (v1 Pitfall 2/4)
  jpa:
    hibernate:
      ddl-auto: validate
```

激活：`SPRING_PROFILES_ACTIVE=postgres` 或 `java -jar app.jar --spring.profiles.active=postgres` `[CITED: docs.spring.io/spring-boot/4.0/reference/features/external-config.html]`

### Pattern 2: Testcontainers PG IT with @ServiceConnection (DATA-05)
**What:** `*IT` 类用 `@Container @ServiceConnection PostgreSQLContainer` 注入 datasource；`@DynamicPropertySource` 仅用于 **非 datasource** 属性（`jsonFormat`、动态 `mock.port`）。
**When to use:** `MigrationPostgresIT`、新 `PostgresSmokeIT`。
**Example:**
```java
// Source: MigrationPostgresIT.java (existing) + testcontainers.com guides
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class PostgresSmokeIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void pgOnlyOverrides(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
        registry.add("mock.port", () -> findFreePort());
    }
    // POST /api/endpoints → GET mock plane → assert 200 + body
}
```

**推荐：** `jsonFormat` 在 `application-postgres.yml` 已设为 `""` 时，IT 中的 `@DynamicPropertySource` 可仅保留 `mock.port`；保留显式 override 作为双保险，与现有 `MigrationPostgresIT` 一致。

### Pattern 3: docker-compose Team Deploy (D-12/D-13)
**What:** 两服务 `app` + `postgres`；PG 用 named volume；app 设 `SPRING_PROFILES_ACTIVE=postgres` 与 `SPRING_DATASOURCE_*` 指向服务名 `postgres`。
**When to use:** 团队共享部署参考；**不**引入 `spring-boot-docker-compose` 运行时依赖（CONTEXT 锁定显式 env）。
**Example:**
```yaml
# Source: compose spec + CONTEXT D-12/D-16
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: mockboard
      POSTGRES_USER: mockboard
      POSTGRES_PASSWORD: mockboard
    volumes:
      - mockboard_pg_data:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U mockboard -d mockboard"]
      interval: 5s
      timeout: 5s
      retries: 5

  app:
    build: .
    ports:
      - "8080:8080"
      - "8081:8081"
    environment:
      SPRING_PROFILES_ACTIVE: postgres
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/mockboard
      SPRING_DATASOURCE_USERNAME: mockboard
      SPRING_DATASOURCE_PASSWORD: mockboard
    depends_on:
      postgres:
        condition: service_healthy

volumes:
  mockboard_pg_data:
```

**Discretion 建议：** `app` 使用 `build: .`（与现有 Dockerfile 一致），不 jar 挂载——单 jar 部署与 v1 一致。

### Pattern 4: start-dev.ps1 -Postgres (D-03)
**What:** `-Postgres` 时设置 `SPRING_PROFILES_ACTIVE=postgres`；PG 实例由 `docker compose up postgres -d`（仅 DB 服务）或本机已有 PG 提供。
**推荐 wiring:** 脚本检测 compose 文件存在时，先 `docker compose up postgres -d`（或 `podman compose`），默认 URL `jdbc:postgresql://localhost:5432/mockboard` 与 compose 中 `POSTGRES_*` 对齐；仍用 dev 端口 18080/18081。

### Anti-Patterns to Avoid
- **在 PG profile 保留 H2 driver/URL INIT 子句:** PG JDBC URL 不得含 `INIT=CREATE DOMAIN`。
- **为 PG  fork Flyway 脚本:** 违反 v1 单套脚本原则。
- **仅在 IT 设 `jsonFormat: ""` 而生产 profile 遗漏:** compose/云部署种子 INSERT 会在 PG 上失败。
- **compose 用 bind mount 而非 named volume 存 PG 数据:** `docker compose down` 易误删；D-12 要求 named volume。
- **扩大 Actuator 暴露面:** 保持 `health,info` only（ASVS）。

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| DB 健康检查 | 自定义 `/api/db-health` | Actuator `DataSourceHealthIndicator` | Boot 自动注册；反映连接池状态 |
| PG 连接属性注入 (IT) | 手写 JDBC URL 拼接 | `@ServiceConnection` + `PostgreSQLContainer` | 端口/凭证自动同步 |
| Schema 版本管理 | 手工 DDL | Flyway V1–V3（已有） | 团队可复现；CI 已验证 |
| H2→PG bulk 数据迁移 | 自研 ETL 工具 | 文档「从零开始」+ Phase 11 IMEX pointer | CONTEXT 明确 deferred |
| 连接池 | 自定义池 | HikariCP（Boot 默认） | 生产级；可选手调 `maximum-pool-size` |

**Key insight:** Phase 8 的价值是**证明 v1 存储抽象在配置层可切换**——所有艰难的可移植性工作已在 Phase 1 完成；本阶段只做 profile/YAML/compose/文档/IT 加厚。

## Runtime State Inventory

> Phase 8 涉及数据库运行时切换（非 rename），记录存量数据与切换策略。

| Category | Items Found | Action Required |
|----------|-------------|-----------------|
| Stored data | H2 文件库 `./data/mockboard.*`（本地 dev 默认） | **保留不动**（D-06）；切换 PG 不迁移 H2 内容 |
| Stored data | PG compose named volume `mockboard_pg_data` | Flyway 空库建表；用户在 UI **重建** Mock 配置（D-04） |
| Live service config | 无 git 外部署态 | DEPLOY.md 说明 env/profile；compose 示例 |
| Secrets/env vars | `SPRING_DATASOURCE_*`（新）；`MOCKBOARD_DATA_DIR`（H2 only） | 文档对照表；**勿**将生产密码写入 git |
| Build artifacts | 现有 `target/mock-board-*.jar`、Docker 镜像 | 无迁移；compose `build: .` 重建 |

**Nothing found:** OS-registered state、未导出 n8n/外部 UI 配置 — 无。

## Common Pitfalls

### Pitfall 1: PG profile 未覆盖 `jsonFormat` placeholder
**What goes wrong:** V1 种子 INSERT 在 PG 上语法错误（`FORMAT JSON` 不被 PG 接受）。
**Why it happens:** `application.yml` 默认 `jsonFormat: "FORMAT JSON"` 面向 H2；profile 未覆盖时 PG 继承错误值。
**How to avoid:** `application-postgres.yml` 设 `spring.flyway.placeholders.jsonFormat: ""`；IT 双保险 override。
**Warning signs:** PG 启动 Flyway 失败；`MigrationPostgresIT` 红。

### Pitfall 2: 误以为 H2 MODE=PostgreSQL 等于真实 PG（v1 延续）
**What goes wrong:** 仅 H2 绿就宣称 DATA-05 完成；遗漏 PG 特有行为（`jsonb`、索引、`DROP INDEX IF EXISTS`）。
**How to avoid:** `mvn verify` 必须跑 `MigrationPostgresIT` + smoke IT；扩展 V1–V3 表存在性断言。
**Warning signs:** 无 `*IT` 在 verify 阶段；仅 Surefire 绿。

### Pitfall 3: compose `depends_on` 无 healthcheck — app 抢跑连不上 PG
**What goes wrong:** app 在 PG 未 ready 时启动，Flyway 连接失败。
**How to avoid:** postgres `healthcheck` + `depends_on: condition: service_healthy`。
**Warning signs:** 间歇性启动失败；日志 `Connection refused`。

### Pitfall 4: `-Postgres` 本地联调无 PG 实例
**What goes wrong:** `start-dev.ps1 -Postgres` 设了 profile 但无数据库监听。
**How to avoid:** 脚本先 `compose up postgres -d` 或文档说明需自备 PG；默认 URL 与 compose credentials 一致。
**Warning signs:** `Connection to localhost:5432 refused`。

### Pitfall 5: Testcontainers 在 Windows 无容器运行时
**What goes wrong:** `mvn verify` 因 IT 失败。
**Why it happens:** Docker Desktop 未装；Podman machine 未启动。
**How to avoid:** 沿用 v1：`DOCKER_HOST` 指向 Podman socket；`TESTCONTAINERS_RYUK_DISABLED=true`（rootless）；`podman machine start`。
**Warning signs:** `Could not find a valid Docker environment`。

### Pitfall 6: 在 PG profile 仍暴露 H2 console 或扩大 Actuator
**What goes wrong:** 攻击面扩大（ASVS V14）。
**How to avoid:** 基线已 `spring.h2.console.enabled: false`；PG profile 不引入 `h2` starter 控制台；保持 `health,info`。
**Warning signs:** `/h2-console` 可访问；`/actuator/env` 暴露。

## Code Examples

### application-postgres.yml（完整推荐草案）
```yaml
# Source: Spring Boot 4 external config + v1 jsonFormat pattern
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/mockboard}
    username: ${SPRING_DATASOURCE_USERNAME:mockboard}
    password: ${SPRING_DATASOURCE_PASSWORD:mockboard}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: ${SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE:10}
  flyway:
    placeholders:
      jsonFormat: ""
```

环境变量 relaxed binding：`SPRING_DATASOURCE_URL` → `spring.datasource.url` `[CITED: Spring Boot external config]`

### MigrationPostgresIT — V1–V3 schema 断言（扩展方向）
```java
// Source: existing MigrationPostgresIT + V1/V2/V3 SQL files
@Autowired JdbcTemplate jdbc;

@Test
void flywayAppliesV1ThroughV3OnRealPostgres() {
    assertThat(tableExists("mock_endpoint")).isTrue();
    assertThat(tableExists("global_settings")).isTrue();
    assertThat(tableExists("request_log")).isTrue();
    assertThat(indexExists("idx_request_log_timestamp")).isTrue();
    // V2: method+path unique index dropped
    assertThat(indexExists("idx_mock_endpoint_method_path")).isFalse();
    // seed + JSON round-trip (existing test)
}
```

### PostgresSmokeIT — 烟囱（admin + dispatch）
```java
// Pattern from BranchDispatchIT / RequestLogIT + @ServiceConnection
@Test
void createEndpointOnPostgresAndDispatch() {
    String path = "/pg-smoke-" + UUID.randomUUID();
    var created = adminClient().post().uri("/api/endpoints")
        .body(minimalCreateRequest("GET", path))
        .retrieve().body(MockEndpointCreateResponse.class);
    assertThat(created).isNotNull();

  var hit = mockClient().get().uri(path)
        .exchange((req, res) -> res.getStatusCode());
    assertThat(hit.value()).isEqualTo(200);
}
```

### DEPLOY.md env 对照表（片段）
| 变量 | 用途 | 示例 |
|------|------|------|
| `SPRING_PROFILES_ACTIVE` | 激活 PG | `postgres` |
| `SPRING_DATASOURCE_URL` | JDBC URL | `jdbc:postgresql://host:5432/mockboard` |
| `SPRING_DATASOURCE_USERNAME` | DB 用户 | `mockboard` |
| `SPRING_DATASOURCE_PASSWORD` | DB 密码 | *(secret)* |
| SSL（文档 only） | 托管 PG | `...?sslmode=require` |

### 健康检查验证
```bash
curl -s http://localhost:8080/actuator/health
# Expect: "status":"UP" and db component UP when PG connected
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| H2-only 生产 | Profile 切换 H2/PG | Phase 8 | 团队可上 PG |
| MigrationPostgresIT 仅 V1 语义 | V1–V3 全量断言 | Phase 8 | DATA-05 完整覆盖 |
| 无 compose 参考 | docker-compose.yml | Phase 8 | DATA-06 可复制部署 |
| H2→PG 数据迁移工具 | 从零开始 + Phase 11 IMEX | Phase 8 docs | DATA-07 官方路径 |

**Deprecated/outdated:**
- 为 PG 维护第二套 Flyway 脚本 —  Never（v1 起已废弃）
- `@DynamicPropertySource` 手写 datasource URL（有 `@ServiceConnection` 时）— IT 中仅保留 placeholder/mock.port override

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | V2 `DROP INDEX IF EXISTS` 与 V3 `request_log` DDL 在 PG 16 上无方言问题 | Validation | 扩展 IT 失败；需微调 SQL |
| A2 | `start-dev.ps1 -Postgres` 通过 `compose up postgres -d` 提供本地 PG 可接受 | Pattern 4 | 用户无 compose CLI 时需文档备选 |
| A3 | Podman 6 + Testcontainers 2.0.5 与 v1 相同 env 仍满足 verify | Environment | CI/本机 IT 失败 |

**若 A2 需用户确认：** 本地联调是否强制依赖 compose 拉起 PG，还是允许连接已有实例。

## Open Questions

1. **PG smoke IT 类名与基类抽取**
   - What we know: CONTEXT 留给 Discretion；`PostgresSmokeIT` 与 `MigrationPostgresIT` 可共享 Testcontainers 配置。
   - Recommendation: 独立 `PostgresSmokeIT`；可选 package-private `AbstractPostgresIT` 放 `@Container` + `jsonFormat` 若重复超 10 行再抽。

2. **compose 是否映射 PG 端口到 host**
   - What we know: Testcontainers 自管；本地 `-Postgres` 需 host 访问。
   - Recommendation: `ports: ["5432:5432"]` 便于本地 dev；生产文档说明勿暴露公网。

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Build/run | ✓ | 21.0.11 LTS | `build.ps1` / toolchains |
| Maven | `mvn verify` | ✓ | 3.9.3 | `mvnw.cmd` |
| Node.js | Frontend (verify 全量) | ✓ | v24.5.0 | — |
| Docker CLI | compose 文档示例 | ✗ | — | **Podman 6.0.0** + `podman compose` |
| Podman | Testcontainers IT (v1 路径) | ✓ | 6.0.0 | 需 `podman machine start` + `DOCKER_HOST` |
| PostgreSQL (host) | `-Postgres` 联调 | — | — | compose 仅 DB 服务 |
| Testcontainers | DATA-05 IT | ✓ (经 Podman) | BOM 2.0.5 | 无 fallback — verify 阻塞 |

**Missing dependencies with no fallback:**
- 容器运行时完全不可用时 `mvn verify` 失败（D-10 不允许跳过 IT）

**Missing dependencies with fallback:**
- Docker CLI 缺失 → Podman + `DOCKER_HOST` + `TESTCONTAINERS_RYUK_DISABLED=true`（v1 01-05 已验证）

**Podman 本机探测 (2026-07-02):** `podman version 6.0.0` ✓；`docker` 不在 PATH。

## Validation Architecture

> `workflow.nyquist_validation: true` in `.planning/config.json`

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 + Spring Boot 4.1.0 Test + Testcontainers 2.0.5 |
| Config file | `pom.xml` surefire/failsafe split |
| Quick run command | `./build.ps1 -q test` (H2 unit `*Test` only) |
| Full suite command | `./build.ps1 verify` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DATA-04 | `postgres` profile 启动连 PG | integration | `./build.ps1 -q -Dit.test=PostgresSmokeIT verify` | ❌ Wave 0 |
| DATA-04 | 无 profile 仍 H2 默认 | unit/integration | `./build.ps1 -q test` + existing `HealthCheckTest` | ✅ |
| DATA-05 | V1–V3 Flyway on real PG | integration | `./build.ps1 -q -Dit.test=MigrationPostgresIT verify` | ✅ (extend) |
| DATA-05 | PG admin+mock 烟囱 | integration | `./build.ps1 -q -Dit.test=PostgresSmokeIT verify` | ❌ Wave 0 |
| DATA-06 | Actuator DB health UP | integration | smoke IT + manual `curl /actuator/health` in DEPLOY.md | ✅ partial |
| DATA-07 | H2 默认不变 | unit | `./build.ps1 -q test` | ✅ |
| DATA-07 | PG 空库 Flyway 建表 | integration | `MigrationPostgresIT` seed count ≥ 1 | ✅ partial |

### Sampling Rate
- **Per task commit:** `./build.ps1 -q -Dit.test=<ChangedIT> verify` when touching PG path
- **Per wave merge:** `./build.ps1 verify`
- **Phase gate:** Full `./build.ps1 verify` green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `src/main/resources/application-postgres.yml` — DATA-04/06
- [ ] `src/test/java/com/mockboard/PostgresSmokeIT.java` — DATA-05 smoke
- [ ] `MigrationPostgresIT` V1–V3 schema assertions — DATA-05
- [ ] `docker-compose.yml` — DATA-06 deploy reference
- [ ] `docs/DEPLOY.md` — DATA-06/07
- [ ] `scripts/start-dev.ps1 -Postgres` — D-03
- [ ] Dockerfile dual-mode comments/ENV docs (if needed) — D-13

## Security Domain

> `security_enforcement: true`, ASVS L1

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | v2.0 无管理面登录 |
| V3 Session Management | no | — |
| V4 Access Control | no | 部署层隔离 |
| V5 Input Validation | yes | 既有 Jakarta Validation on admin DTOs |
| V6 Cryptography | partial | PG SSL 文档 `sslmode=require`；密码仅 env |
| V14 Configuration | yes | 无 H2 console；Actuator `health,info` only；DS 凭证不入库 |

### Known Threat Patterns for Spring Boot + PostgreSQL

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| 明文 DB 密码入 git | Information Disclosure | `SPRING_DATASOURCE_PASSWORD` env/secret；DEPLOY.md 示例用占位 |
| 过度 Actuator 暴露 | Information Disclosure | 保持 `management.endpoints.web.exposure.include: health,info` |
| SQL 注入 | Tampering | JPA 参数化；Flyway 静态 DDL |
| 未加密 PG 连接（云） | Information Disclosure | 文档 JDBC `sslmode=require`（D-18） |

## Sources

### Primary (HIGH confidence)
- `pom.xml`, `application.yml`, `MigrationPostgresIT.java`, V1–V3 SQL — codebase verified
- [Spring Boot 4.0 Externalized Configuration](https://docs.spring.io/spring-boot/4.0/reference/features/external-config.html) — profiles, env binding
- [Spring Boot 4.0 Actuator Health](https://docs.spring.io/spring-boot/4.0/reference/actuator/endpoints.html) — DataSourceHealthIndicator

### Secondary (MEDIUM confidence)
- [Testcontainers + Flyway guide](https://testcontainers.com/guides/working-with-jooq-flyway-using-testcontainers/) — @ServiceConnection pattern
- `.planning/milestones/v1.0-phases/01-persistence-foundation/01-RESEARCH.md` — Pitfall 2 jsonFormat/jsonb
- v1 `01-05-SUMMARY.md` — Podman + Testcontainers env

### Tertiary (LOW confidence)
- Community docker-compose + Spring Boot blog patterns — compose structure only; env names cross-checked with Spring docs

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — no new deps; patterns exist in repo
- Architecture: **HIGH** — CONTEXT locked; codebase seam clear
- Pitfalls: **HIGH** — v1 Pitfall 2/4 directly applicable

**Research date:** 2026-07-02
**Valid until:** 2026-08-02 (stable stack; 30 days)
