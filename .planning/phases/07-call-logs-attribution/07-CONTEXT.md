# Phase 7: 调用日志与命中归因 - Context

**Gathered:** 2026-06-30
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 6 故障注入与完整 dispatch 管线之上，为 mock 平面每次调用提供 **异步、有界** 的请求日志，并在管理 UI 中可 **分页查看、基础过滤、展开归因详情**（LOG-01/02/03）。日志记录命中路径（含兜底/未匹配/延迟饱和），展示「为何命中」摘要（接口级计分 + 分支级规则匹配），**不阻塞响应线程**。

**不在本阶段：** 请求/响应 body 全量存储、敏感信息脱敏、WebSocket 实时推送、日志保留策略 UI 配置、Actuator 指标大盘、导出/下载日志、按 branch 高级过滤、GraalJS 脚本归因、多实例日志聚合。

</domain>

<decisions>
## Implementation Decisions

### 日志字段与粒度
- **D-01:** 请求侧记录 **最小元数据集**：`timestamp`、`method`、`normalizedPath`、`statusCode`、`endpointId`、`branchId`、`endpointVersion`、**总耗时**（wall-clock，含延迟等待）、**clientIp**（`remoteAddr`，若有 `X-Forwarded-For` 则优先记录）。
- **D-02:** **不记录** 请求 body 原文；仅记 **body 大小**（字节）及是否触及匹配侧体积上限标记。
- **D-03:** **不记录** 响应 body 原文；记 `statusCode`、`contentType`、**响应体大小**（字节）。
- **D-04:** **不记录** 响应 header。
- **D-05:** v1 **不脱敏** — Authorization/Cookie 等原样不单独处理（团队内网调试工具假设）。
- **D-06:** 记录 Phase 6 路径标记：`delayMs`（若配置）、`delaySaturated`（503 饱和）、`templateRenderFailed`（模板渲染失败）等布尔/数值标记；不强制存完整 error message 文本。

### 命中归因（LOG-02）
- **D-07:** 默认展示 **摘要归因**：接口胜出原因 + 分支命中原因（非完整候选淘汰追踪）。
- **D-08:** **接口级（Stage 1）**：展示 method 特异性、**priority 值**、path 类型（精确 / 路径参数 / 正则）等 **计分说明**。
- **D-09:** **分支级（Stage 2）**：展示 **命中的 query/header/body 规则摘要列表**；默认分支兜底时明确标注「默认分支兜底」。
- **D-10:** UI 呈现：**行内 Tag 摘要** + **点击行展开**完整归因与请求元数据（与表格行展开详情合一）。
- **D-11:** 记录命中时刻的 **`endpointVersion`**（`MatchResult` 已有字段），归因区可标注配置版本。

### 未命中与兜底路径
- **D-12:** **全部 dispatch 路径都写日志**：`matched`、`catchall`、`global_fallback`、`no_match`（404）、`delay_saturated`（503）。
- **D-13:** 使用 **`outcome` 枚举类型标记**（非仅靠空 endpointId）；与 status 并列展示。
- **D-14:** 未命中/兜底归因区展示 **文字说明**（如「无接口匹配 method+path」「所有非默认分支不匹配，走默认分支」）。

### 存储、保留与异步写入（LOG-03）
- **D-15:** 日志持久化到 **数据库表**（JPA 实体 + Flyway），与现有 H2 存储模式一致。
- **D-16:** 容量策略：**按条数上限**，超出 **删除最旧** 记录（FIFO 淘汰）。
- **D-17:** 默认上限 **10,000 条**；分页默认 **20 条/页**；异步写入队列默认深度 **1,000** — 均可 **`application.yml` 覆盖**（MVP **不暴露 UI 配置**，与 Phase 6 delay pool 一致）。
- **D-18:** 异步模型：**有界队列 + 后台 worker 批量写 DB**；请求/dispatch 线程 **仅 enqueue**，不得在响应路径上做同步 DB 写入。
- **D-19:** 提供 **UI「清空全部」** 按钮 + **二次确认**；对应 Admin API 删除全部日志。

### 日志 UI 与导航（LOG-01）
- **D-20:** 顶栏新增 **「调用日志」** 菜单项，独立 **`/logs`** 路由页面。
- **D-21:** 接口列表 **操作列** 增加「查看日志」，跳转 `/logs` 并 **预填 endpoint 过滤**。
- **D-22:** 单条详情：**表格行展开**（非独立 Drawer/详情页路由）。
- **D-23:** 基础过滤：**endpoint**、**method**、**status**、**时间范围**。
- **D-24:** 列表更新：**手动刷新**按钮（与接口列表一致）；v1 不做自动轮询/WebSocket。

### Claude's Discretion
- `outcome` 枚举精确命名与 DB 列类型；归因 JSON 结构与序列化格式。
- 异步队列满时的降级策略（丢弃新日志 vs 阻塞 enqueue — 须保证不阻塞响应线程）。
- 批量写入批次大小与 flush 间隔；淘汰最旧记录的执行时机（同步于写入 vs 定时任务）。
- Admin REST API 路径命名、分页参数、OpenAPI 文档细节。
- 归因引擎实现方式（dispatch 时构建 vs 匹配引擎扩展返回 `MatchExplanation`）。
- E2E 测试具体断言与耗时阈值。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — LOG-01/02/03（v1）
- `.planning/ROADMAP.md` — Phase 7 goal、07-01/07-02 plan hints、success criteria
- `.planning/PROJECT.md` — 核心价值链；Active 需求「UI 可查看调用日志」
- `.planning/STATE.md` — Phase 7 当前焦点；虚拟线程/异步约束

### Prior phase context (dispatch & matching)
- `.planning/phases/04-multi-response-branches/04-CONTEXT.md` — 两阶段匹配、`endpointId`+`branchId` 预留（D-18）、默认分支语义
- `.planning/phases/05-template-dynamic-response/05-CONTEXT.md` — 模板渲染失败 500 JSON、body 体积上限
- `.planning/phases/06-fault-injection/06-CONTEXT.md` — 异步延迟、`delay pool saturated` 503、dispatch 时序

### Testing & conventions
- `.cursor/rules/automated-testing.mdc` — 新功能/UI 行为必须同变更交付自动化测试
- `CONVENTIONS.md` — 分层测试与 Definition of Done

### Implementation touchpoints
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — mock 平面入口；已有 `MATCHED_ENDPOINT_ID_ATTR` / `MATCHED_BRANCH_ID_ATTR`
- `src/main/java/com/mockboard/engine/matching/MatchResult.java` — `endpointId`、`branchId`、`endpointVersion`
- `src/main/java/com/mockboard/engine/routing/RoutingTable.java` — Stage 1 接口选择
- `src/main/java/com/mockboard/engine/matching/BranchSelector.java` — Stage 2 分支选择
- `src/main/java/com/mockboard/engine/matching/MatchScorer.java` — 接口 priority/特异性排序
- `src/main/java/com/mockboard/engine/matching/BranchScorer.java` — 分支特异性计分
- `mock-board-ui/src/App.tsx` — 顶栏导航与路由（新增 `/logs`）
- `mock-board-ui/src/components/EndpointTable.tsx` — 操作列扩展「查看日志」

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MockDispatchFilter` — 所有 mock 请求必经；已 setAttribute 记录 `endpointId`/`branchId`；兜底链与 503 饱和路径均在此
- `MatchResult` — 含 `endpointId`、`branchId`、`endpointVersion`；扩展归因 payload 的自然挂载点
- `EndpointTable` + `App.tsx` 水平 Menu/Routes — 复用 Ant Design Table 分页、Flex 布局、message 错误提示模式
- `GlobalFallbackSettings` — 全局设置页模式可参考（本阶段日志保留策略不放 UI）
- JPA + Flyway + `MockEndpoint` 审计字段模式 — 新 `RequestLog` 实体可沿用

### Established Patterns
- Admin API under `server.port`；mock 平面 under `mock.port` — 日志写入在 dispatch 侧触发，读取 API 在 admin 侧
- 扁平 JSON 错误风格（`error` 键）— 日志 outcome 标记应与之语义对齐
- Phase 6：`application.yml` 服务端配置敏感参数，MVP 不暴露 UI
- Vitest + RTL 组件测试；Playwright E2E 用户旅程 — 本阶段需覆盖「调用 → 日志可见 → 归因展开」

### Integration Points
- `MockDispatchFilter.doFilterInternal` — enqueue 日志事件（所有 outcome 分支）
- 新 Admin controller `GET /admin/logs`（分页+过滤）、`DELETE /admin/logs`（清空）
- `App.tsx` 顶栏 Menu 第三项 + `Routes` 新页面
- `EndpointTable` 操作列 Link 到 `/logs?endpointId=...`

</code_context>

<specifics>
## Specific Ideas

- 归因 UI：**行内 Tag**（如 outcome、status、延迟标记）+ **展开行**看完整规则列表与接口计分说明
- 接口列表「查看日志」应 **预填过滤**，减少从全局页手动筛选的步骤
- 默认容量：**10,000 条 / 20 条每页 / 队列 1,000** — 实现可在 yml 调优，用户不在 UI 改

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 7-调用日志与命中归因*
*Context gathered: 2026-06-30*
