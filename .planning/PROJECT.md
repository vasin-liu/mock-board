# mock-board(第三方接口模拟与响应服务)

## What This Is

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 Matching Studio 配置 REST/HTTP 接口：按 method、path、query、header、body 多维匹配（含 `JSON_ASSERT` 路径断言 / OR 组，以及 `MULTIPART_FIELDS` 表单字段规则），在多个响应分支间确定性命中，返回静态、Handlebars 模板或 GraalJS 脚本动态响应，并可注入延迟、错误码与扩展故障（超时/RST/畸形）。抽屉内试匹配支持粘贴样例、multipart 部件样本、调用日志快照回放、near-miss 解释，以及带确认的本机 mock 面真发（含真实 multipart）。调用日志详情可按需重算与试匹配同构的 near-miss，并在快照不完整时给出中文诚实提示。配置持久化到 H2 或 PostgreSQL 供团队共享，保存后即时生效无需重启；支持版本化 JSON 导入导出与 OpenAPI 3.x 批量生成端点草稿。

## Core Value

打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠，其它一切都围绕它展开。

## Current State

**Shipped v2.4 (2026-08-12):** Multipart Matching + Log Near-Miss — Phases 23–25, 19 plans, 10/10 requirements, verified_closeout (phase VERIFICATIONs; open-artifact audit clear; formal milestone audit skipped).

Delivered on top of v2.3: capped multipart Parts parse + field-name match with Chinese diagnose; Matching Studio multipart rules + try-match `Sample.parts` parity + live MultiValueMap send; Call Logs expand isomorphic near-miss via recompute + honesty Alerts (`BranchSelector` / persist unchanged).

Prior: **v2.3 (2026-08-06)** Matching Debug Depth; **v2.2 (2026-08-04)** Matching Studio; **v2.1 (2026-07-30)** Matching UX + JSON body asserts; **v2.0 (2026-07-29)** Production Power; **v1.0 (2026-07-01)** REST/HTTP MVP.

## Current Milestone

**Awaiting next milestone** — run `/gsd-new-milestone` to define v2.5+ scope.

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
- ✓ Matching Studio Drawer IA（匹配/响应/故障/试匹配 Tabs + sticky identity）—— v2.2 (Phase 17)
- ✓ 试匹配 dry-run（粘贴/日志回放、草稿优先、无 mock 面副作用）—— v2.2 (Phase 18)
- ✓ JSON_ASSERT OR 组（引擎 OR-of-AND、校验 caps、UI 组内且组间或、归因、IMEX）—— v2.2 (Phase 19)
- ✓ 调用日志可选 request snapshot，body 截断存储（TRY-F01 / SNAP-*）—— v2.3 (Phase 20)
- ✓ 试匹配结果展示 near-miss 分支与失败断言摘要（MATCH-F08，仅面板）—— v2.3 (Phase 21)
- ✓ 试匹配默认 dry-run；带确认的面板「真发」到本服务 mock 面（MATCH-F06 / LIVE-*）—— v2.3 (Phase 22)
- ✓ multipart/form-data 按字段名匹配（MATCH-F04 字段规则）—— v2.4 (Phases 23–24)
- ✓ Matching Studio multipart 规则 + 中文帮助/摘要 —— v2.4 (Phase 24)
- ✓ 试匹配 multipart `Sample.parts` 与 live 语义一致 + 真发 multipart —— v2.4 (Phase 24)
- ✓ 调用日志详情同构 near-miss（重算 + 诚实提示）—— v2.4 (Phase 25)

### Active

*(None — define next milestone via `/gsd-new-milestone`.)*

### Out of Scope

- WebSocket / 消息队列 / SOAP —— 仍聚焦 REST/HTTP
- 认证 / 加密 / 签名校验 —— auth header 仅作匹配维度；管理面登录后续里程碑
- Webhook 主动回调 —— Future NOTIF-01
- 直接嵌入 MockServer/WireMock —— 自研引擎保持演进自由
- 未沙箱脚本 —— 共享服务器等同 RCE 风险
- 实时多人协同编辑 —— 用持久化 + 导入导出替代
- text / raw / XML 非 JSON body 匹配 —— MATCH-F04-EXT Future
- OpenAPI → JSON_ASSERT 草稿 —— MATCH-F05 Future
- 完整布尔 AST / 嵌套 OR-AND —— MATCH-F07 Future
- Always-on near-miss in mock 404 bodies —— NEAR-F01 Future
- Persist near-miss on `request_log` —— LOGN-F01 rejected for v2.4
- FILENAME_CONTAINS / 二进制文件内容相等 —— Future / anti-feature
- 强制 Flyway 改写历史 `JSON_PATH` —— 兼容保留 + 可选 UI 转换（已交付）
- Podman 本地镜像构建 / IMEX multi-sibling MERGE UX —— OPS-F01 / IMEX-F01 结转
- 代理转发 / 录制回放 / 状态机 —— 新能力轨道
- Historical config versioning for「请求当时」near-miss —— Future

## Context

**Shipped v1.0 (2026-07-01):** 7 phases, 39 plans, ~13k LOC (Java + TS/TSX), 138 commits over 12 days.

**Shipped v2.0 (2026-07-29):** 7 phase units (8–12 + 12.1/12.2), 39 plans, 208 commits since v1.0, ~+39k/−0.3k LOC across 411 files.

**Shipped v2.1 (2026-07-30):** 4 phases (13–16), 16 plans, verified_closeout; matching UX + JSON body asserts.

**Shipped v2.2 (2026-08-04):** 3 phases (17–19), 14 plans, verified_closeout; Matching Studio + try-match + OR assert groups. Git range `v2.1`→`v2.2`: 89 commits · 107 files · +14,880/−1,475.

**Shipped v2.3 (2026-08-06):** 3 phases (20–22), 18 plans, verified_closeout; snapshot + near-miss + confirmed live send. Git range `v2.2`→`v2.3`: 130 commits · 111 files · +16,292/−822.

**Shipped v2.4 (2026-08-12):** 3 phases (23–25), 19 plans, verified_closeout; multipart field match + Studio/try-match + log near-miss. Git range `v2.3`→`v2.4`: 90 commits · 132 files · +16,883/−1,376.

**Stack:** JDK 21, Spring Boot 4.1, Spring MVC + virtual threads, JPA/H2 + PostgreSQL profile, Flyway, Handlebars, GraalJS, React 19 + Ant Design 6 + Vite 8, Vitest + Playwright.

**Architecture:** 双端口隔离（admin / mock），不可变 `RoutingTable` 快照，GraalJS 沙箱脚本 bulkhead，异步故障调度，版本化 IMEX + OpenAPI import → 单次 `RouteRegistry.rebuild`；`JSON_ASSERT`（含 OR 组）与 `MULTIPART_FIELDS` 与 legacy `JSON_PATH` 并存；试匹配复用 `matchContext` + `AttributionBuilder`（evaluate 不写日志）；panel near-miss 与 Call Logs diagnose-from-log 共用 `NearMissDiagnostics` + `NearMissSection`（永不改 `BranchSelector`）；live send 经 loopback RestClient（含真实 multipart）。

## Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x
- **Engine**: 自研 Mock 引擎，借鉴 WireMock/Mockoon
- **Storage**: H2 本地默认；PostgreSQL 生产可切换（已交付）
- **Deployment**: 服务器部署 + DB 共享配置
- **Scope**: REST/HTTP（v1–v2.4）；不做 F05/F07/NEAR-F01/LOGN-F01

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
| Multi-assert = AND | 与 Query/Header 列表语义一致 | ✓ Good — ASSERT-01；OR 仅限 assert 组 |
| Op matrix frozen Phase 13 = HELP source of truth | UI/help 不得漂移引擎语义 | ✓ Good — Phase 14 |
| schemaVersion 1 additive; unknown BodyMatchType fail-loud | 旧 runtime 不得静默丢弃 JSON_ASSERT | ✓ Good — COMPAT-01 |
| v2.2 = Drawer IA → try-match → OR asserts | 编辑面与试匹配耦合；引擎 OR 后置；不做 multipart/真发 | ✓ Good — shipped |
| Try-match evaluate-only（无面板真发） | 共享服务器副作用风险；MATCH-F06 Future | ✓ Good — TRY-05；v2.3 以确认门补齐真发 |
| Shared EndpointIndexer for draft/live parity | 试匹配与 live rebuild 不得分叉 | ✓ Good — Phase 18 |
| Additive assertGroups; groups-win; D-03 save policy | 单组扁平化；多组不 flatten OR | ✓ Good — Phase 19 |
| Attribution `\|\|` / `&&`；Q/H 不变 | 避免跨维度 OR 误解 | ✓ Good — OR-04 |
| v2.3 = snapshot → near-miss → confirmed live | 依赖安全；默认 dry-run；不做 F04/F05/F07 | ✓ Good — shipped |
| Snapshot default off + redact Auth/Cookie | 共享部署密钥与 DB 体积 | ✓ Good — SNAP-02/04 |
| Near-miss only on evaluate; never BranchSelector | 诊断不得改变线上命中 | ✓ Good — NEAR-03/04 |
| Separate `/try-match/live` + confirm + saved-only | SSRF/副作用可控；草稿不真发 | ✓ Good — LIVE-01..04 |
| v2.4 = engine → Studio/try-match → log near-miss | 引擎先于 UI；日志诊断依赖 multipart diagnose + snapshot honesty | ✓ Good — shipped |
| Multipart via servlet Parts; zero new MIME deps | STACK；mime4j 仅逃生舱 | ✓ Good — Phase 23 |
| Soft-miss over-cap (never mock 413 as primary) | 不破坏既有 upload 契约 | ✓ Good — MPART-04 |
| Try-match structured `Sample.parts` (not raw MIME paste) | 避免 mime4j；与 live Parts 同形 | ✓ Good — TRY-01 |
| Live multipart = real MultiValueMap or honesty disable | 禁止假 string body | ✓ Good — Phase 24 D-10 |
| Log near-miss = recompute + shared NearMissSection | 反持久化；反 UI 分叉 | ✓ Good — LOGN-01/02 |
| Honesty Alert for absent/truncated/multipart-opaque | 不假装完整诊断 | ✓ Good — LOGN-03 |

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
*Last updated: 2026-08-12 after v2.4 milestone*
