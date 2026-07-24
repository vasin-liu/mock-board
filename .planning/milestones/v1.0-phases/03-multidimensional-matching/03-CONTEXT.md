# Phase 3: 多维匹配引擎与优先级 - Context

**Gathered:** 2026-06-23
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 2「固定 method + 精确 path → 静态响应」的路由脊柱上，扩展为**多维匹配引擎**：按 method、path（精确 / 路径参数 / Ant 通配 / 正则）、query、header、body 组合匹配，并以**显式 priority + 确定性特异性 + 稳定 tie-break** 选出唯一胜者；无匹配时走**可配置兜底**（MATCH-07），配置变更在持续读流量下通过**不可变快照 + AtomicReference** 安全切换（LIVE-02）。

覆盖 MATCH-01..07 与 LIVE-02。本阶段仍为**每条 mock 一个静态响应**（RESP-04 延续 Phase 2）；多响应分支、状态码/header 配置、编辑删除完善在 Phase 4。路径变量注入响应模板、Handlebars/Faker、请求日志与「为什么命中」inspector 分别在 Phase 5 / Phase 7。

**不在本阶段：** 多响应分支（Phase 4）、模板动态响应（Phase 5）、故障注入（Phase 6）、匹配归因 UI / dry-run 试匹配界面（Phase 7）、多实例配置同步（LISTEN-NOTIFY / version poll，延续 Phase 2 延期项）、multipart body 匹配、高级 JSON 直接编辑 MockConfig。

</domain>

<decisions>
## Implementation Decisions

### 路径匹配语法与归一化
- **D-01:** path **单字段 WireMock 风格**——一个输入框表达精确路径、`/users/{id}` 路径参数、以 `/` 开头的完整正则 pattern、以及 Ant 风格 `*` / `**` 通配；引擎自动识别类型（不在 UI 单独选模式）。
- **D-02:** 正则 path 以 **`/` 开头写完整 pattern**（如 `/users/\d+`），不用 `regex:` 前缀标记。
- **D-03:** Phase 3 **不捕获路径变量**供响应使用（`{id}` 仅参与匹配）；`{{request.path.*}}` 类模板引用留 Phase 5。
- **D-04:** path 重叠时 **特异性分数 → priority → 稳定 id（uuid 字典序）** 三层决胜负；特异性大方向对齐 **WireMock 式**（精确段 > 单段通配 > `**` > `{param}` > 正则，细则由 research 文档化）。
- **D-05:** 延续 **D-11 严格归一化**：配置 path 无尾斜杠；匹配前对请求 path 做同一 `PathNormalizer`（含 **URL decode**、**折叠双斜杠**）；path 字段**不含 query**（query 在独立规则里）。
- **D-06:** path 匹配 **大小写敏感**（延续 Phase 2 D-11）。
- **D-07:** **放开 `UNIQUE(method, path)`**（Flyway 迁移删除该唯一索引）；允许多条相同 method+path 的 mock，靠 query/header/body 条件 + priority 区分。
- **D-08:** 允许 path 为 **`/`** 根路径 mock。
- **D-09:** 非法 path pattern（未闭合 `{`、无效正则等）**保存时校验失败**并提示；输入框下方 **内联示例**（精确、`/users/{id}`、`/api/**`、正则）。
- **D-10:** 列表 path 列 **带类型标签**（精确 / 参数 / 正则 / 通配），便于扫读。

### HTTP method 与候选筛选
- **D-11:** 常规 **per-method** mock；method 下拉增加 **`ANY`** 匹配任意 HTTP 方法。
- **D-12:** 匹配分两阶段：**先筛 method 兼容候选**（具体 method 优于 `ANY`），再在候选集内按特异性 + priority + id 排序。

### 优先级与冲突
- **D-13:** **数字越小越优先**（WireMock 惯例）；新建默认 **5**；合法范围 **1–99**（与现有 schema 默认一致）。
- **D-14:** UI：**预设档位（高/中/低）+ 可展开填精确数字**；列表 **显示 priority 列**；默认排序 **按更新时间降序**（非 priority 排序）。
- **D-15:** priority 与特异性均相同时 **uuid 字典序** tie-break，保证确定性。
- **D-16:** 检测到 **同 method+path 重复** 时 **保存确认弹窗**，提醒用户靠 priority/条件区分。
- **D-17:** **`enabled=false` 完全不参与匹配**（重建快照时仅索引 enabled mock，延续 Phase 2）。

### Query / Header / Body 条件模型
- **D-18:** 已配置的 query、header、body 条件之间为 **AND**；**未配置的维度忽略**（不作为过滤条件）。
- **D-19:** Query 与 Header 各支持：**精确值、正则、存在/不存在（explicit absent）**；每条条件为动态行（名 + 类型 + 值）。Header **名比较大小写不敏感**（HTTP 惯例）。
- **D-20:** Body 支持 **JSON 语义相等、JSONPath、包含子串、正则**（对齐 MATCH-05 全集）。
- **D-21:** JSON 语义提供两种用户可选模式：**完全树相等**（忽略 key 顺序/空白，数组顺序敏感）与 **子集/包含结构**（配置 JSON 为请求 JSON 的子结构即可命中）。
- **D-22:** **空 body 可显式匹配**；GET 等无 body 请求按规则判定「空」。
- **D-23:** 同名 query 多值时 **任一值满足规则即命中**。
- **D-24:** Body 读取：**默认 UTF-8**，尊重 `Content-Type` charset；匹配前 **解码 Content-Encoding（gzip 等）**。
- **D-25:** Body 匹配缓冲 **全局可配置上限**（防 OOM，与 ROADMAP 成功标准 #4 对齐；默认值由 research 与现有 `MockConfig` 1MB 上限协调）。
- **D-26:** **multipart/form-data** 在 Phase 3 **不支持** body 条件匹配（视为不匹配或跳过 body 维度——由 research 定一种一致行为，默认不匹配）。

### 无匹配兜底（MATCH-07）
- **D-27:** 兜底两层：**（1）显式最低 priority 的 `ANY /**` catchall mock** 优先；**（2）管理端「全局设置」页** 配置全局兜底 status + body + Content-Type。
- **D-28:** **catchall mock 优先于全局设置**；两者皆无则 **保持 Phase 2 D-03 固定 404 JSON**（未配置时不改为空 404）。

### 匹配规则 UI（03-04）
- **D-29:** 新建与编辑均在 **宽 Drawer** 内完成；**Tab 分页**：Path（含 method/priority）/ Query / Header / Body。
- **D-30:** Query、Header：**动态行**「添加条件」；Body：**先选匹配模式再显示对应输入**（JSON 编辑器区 / JSONPath 文本 / 正则等）。
- **D-31:** **新建流程即全量**——创建时即可配置匹配 Tab，非「先最简创建再编辑补规则」。
- **D-32:** Phase 3 **不提供高级 JSON 直编 MockConfig**；纯表单驱动。
- **D-33:** Method 下拉含 **ANY**；保存成功 **toast**，若检测到同 path 重复则 **附带检查 priority 提示**。

### 实时生效（LIVE-02）
- **D-34:** 延续 Phase 2 **不可变 `RoutingTable` + `AtomicReference` 整表原子替换**；扩展表内结构与匹配器链，dispatch 仍只读 `routingRef.get()`。本阶段仍 **单节点内存快照**，不做多实例 LISTEN-NOTIFY。

### Claude's Discretion
- **特异性评分明细表**（WireMock 式各 pattern 类型分值）—— research 输出可文档化排序规则与单元测试矩阵。
- **非 JSON body 时 JSON 语义/JSONPath 条件行为**（建议：JSON 类条件不匹配，contains/regex 对解码后字符串仍可用）。
- **Query 参数值大小写是否敏感**—— research 默认建议值敏感，与 HTTP 查询常见习惯对齐。
- **`MockConfig` 内匹配规则 JSON 形状**（倾向 `queryRules[]` / `headerRules[]` / `bodyRule` 嵌套，保持 `@JsonIgnoreProperties(ignoreUnknown = true)` 前向兼容）。
- **全局 body 缓冲默认字节数**与超限时的响应/日志行为。
- **Dry-run /「为什么命中」**：用户交 Claude 决定；建议 Phase 3 **引擎内部记录胜者 id 供后续日志**，**UI 试匹配留 Phase 7**（LOG-02），避免 scope 膨胀。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 核心价值「配置即生效」、自研引擎（WireMock 匹配 + Mockoon 模板）约束
- `.planning/REQUIREMENTS.md` — MATCH-01..07、LIVE-02 定义及 v1 边界
- `.planning/ROADMAP.md` — Phase 3 目标、成功标准、计划草图（03-01..03-04）

### 研究与陷阱
- `.planning/research/ARCHITECTURE.md` — 引擎分层、不可变 `RoutingTable`、matcher 链 + priority、body 语义匹配
- `.planning/research/PITFALLS.md` — **Pitfall 6**（匹配歧义与特异性）、**Pitfall 7**（body  charset/体积/Content-Encoding）、**Pitfall 5**（live reload 竞态）
- `.planning/research/STACK.md` — Jayway JsonPath 3.x、Jackson 3、H2 MODE=PostgreSQL
- `.planning/research/FEATURES.md` — MVP 匹配能力表

### 前序阶段决策
- `.planning/phases/01-persistence-foundation/01-CONTEXT.md` — JSON 文档列 `MockConfig`、乐观锁与审计字段
- `.planning/phases/02-end-to-end-skeleton/02-CONTEXT.md` — `RoutingTable` + `AtomicReference`(D-08)、path 归一化(D-11)、D-03 固定 404 占位、放开 UNIQUE 的延期(D-12)、单静态响应与 status 200(D-01)

### 外部参考（概念，非代码依赖）
- WireMock 请求匹配与 priority 模型 — wiremock.org/docs（borrowed concept per ARCHITECTURE.md）

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `com.mockboard.engine.routing.RoutingTable` / `Route` / `RouteRegistry` / `PathNormalizer` — Phase 2 精确匹配脊柱；本阶段扩展 `match()` 为多候选评分而非单 key Map 查找（或二级索引 + 线性细匹配，由 planning 定）。
- `com.mockboard.domain.MockEndpoint` — 已有 `priority`（默认 5）、`method`、`path`、`enabled`；需 Flyway 删除 `idx_mock_endpoint_method_path` 唯一索引。
- `com.mockboard.domain.MockConfig` — JSON 文档扩展点；追加 `queryRules` / `headerRules` / `bodyRule` 等（D-01/D-02 前向兼容）。
- `com.mockboard.dispatch.MockDispatchFilter` — mock 平面入口；无匹配分支由 D-03 改为读兜底配置 / catchall 路由。
- `mock-board-ui` — `CreateEndpointModal`、`EndpointTable`；扩展为 Drawer + Tab + 动态条件行。

### Established Patterns
- **不可变快照发布**（Phase 2 D-08）：写库 → `rebuild()` → `AtomicReference.set`，读路径无锁。
- **Mock 平面 vs 管理平面**：未匹配响应不用 ProblemDetail（D-03）；兜底响应仍为 mock 平面 JSON。
- **JSON 列演进**：匹配规则进 `MockConfig`，避免 Flyway 拆列。

### Integration Points
- `MockEndpointService` 保存后触发 `RouteRegistry.rebuild()`（延续 LIVE-01）。
- 新增**全局兜底设置** API + UI 页面（与 `/api/endpoints` 并列，前缀仍在 `/api`）。
- 管理端 POST/PUT 校验 path pattern；409 逻辑从「唯一 method+path」转为可选的「重复提醒」而非硬拦（D-16 为确认而非禁止）。

</code_context>

<specifics>
## Specific Ideas

- 用户要求 **中文讨论**；决策以本文档为准。
- 路径、优先级、条件、兜底、UI 五区均深入讨论；路径区多轮澄清（ANY method、Ant 通配、decode/双斜杠等）。
- 对标 **WireMock 单字段 path + priority 数字越小越高 + 特异性** 心智，与 PROJECT.md 设计平权一致。
- 兜底采用 **catchall mock 优于全局设置**，便于团队用普通 mock 条目做「最低优先级兜底」而不必先找设置页。

</specifics>

<deferred>
## Deferred Ideas

- **路径变量捕获进响应模板** — Phase 5（DYN-01）
- **多响应分支与每分支独立匹配** — Phase 4（RESP-01）
- **响应状态码 / header 配置** — Phase 4（RESP-02/03）
- **UI「试匹配 / 为什么命中」dry-run** — Phase 7（LOG-02）；引擎可预埋胜者记录
- **multipart body 匹配** — v1.x 或更后
- **高级 JSON 直编 MockConfig** — 非 Phase 3
- **多实例配置同步（LISTEN-NOTIFY / version poll）** — 延续 Phase 2 延期，超出 LIVE-02 单节点快照范围

None beyond the above — discussion stayed within phase scope.

</deferred>

---

*Phase: 3-多维匹配引擎与优先级*
*Context gathered: 2026-06-23*
