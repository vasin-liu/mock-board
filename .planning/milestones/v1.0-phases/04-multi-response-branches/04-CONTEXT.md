# Phase 4: 多响应分支与接口编辑 - Context

**Gathered:** 2026-06-24
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 3 多维匹配引擎（method/path/query/header/body + priority + 兜底）之上，将数据模型从「一行 mock = 一套条件 + 一个静态响应」演进为「**一个逻辑接口（MockEndpoint 壳）+ 多个响应分支（responses[]）**」。每个分支绑定独立的 query/header/body 匹配条件，命中后返回对应的 **HTTP 状态码、响应 Header、响应体**；并补齐 **接口与分支的编辑、删除、enabled 切换**（EP-02/03、RESP-01/02/03）。

覆盖 EP-02、EP-03、RESP-01、RESP-02、RESP-03。Phase 2/3 的 RESP-04（静态响应体）与 LIVE-01/02（保存即生效、不可变快照）延续。

**不在本阶段：** Handlebars 模板 / Faker / Monaco 编辑器（Phase 5）、故障注入（Phase 6）、调用日志与「为何命中」UI（Phase 7）、高级 JSON 直编 MockConfig、接口导入导出、多实例 LISTEN-NOTIFY。

</domain>

<decisions>
## Implementation Decisions

### 分支数据模型
- **D-01:** `MockConfig.responses[]` 内嵌响应分支数组——**一行 `mock_endpoint` = 一个逻辑接口**，不再「一行 = 一个分支」。
- **D-02:** **接口壳**（顶层 `MockEndpoint` 字段）：`method`、`path`、`priority`、`enabled`、接口级 `description`；**分支内容**在 `responses[]` 内：`id`(UUID)、可选 `name`、`enabled`、分支级 `description`、匹配条件（query/header/body）、响应（status/headers/body/contentType）。
- **D-03:** 匹配条件（`queryRules` / `headerRules` / `bodyRule`）**全部在分支内**；接口壳仅 method + path + priority。
- **D-04:** 每个分支 **UUID + 可选显示名**；`branchId` 由**客户端生成**（`crypto.randomUUID()`）。
- **D-05:** 至少 **1 个分支**；删除最后一个分支时 UI 阻止。
- **D-06:** **有且仅有一个默认分支**（`isDefault: true`）；新建或未指定时**自动将第一个分支标为默认**。
- **D-07:** 默认分支**仅兜底**——其他非默认分支均不匹配时才返回；**忽略默认分支上的匹配条件**（UI 可不展示或禁用条件编辑）。
- **D-08:** **接口级 + 分支级** 双层 `enabled`；`enabled=false` 的分支跳过匹配。
- **D-09:** **接口级 + 分支级** 双层 `description`。
- **D-10:** 不设分支数量硬上限。
- **D-11:** 旧 Phase 3 数据**自动迁移**：应用**启动时一次性**将顶层 `body`/`contentType`/`queryRules`/`headerRules`/`bodyRule` 转为单元素 `responses[]`；**同 method+path 多行合并**为同一接口的多个分支；接口壳 `priority` 取合并行中**最小数字**；默认分支标在**条件最少**的分支上；迁移摘要在**启动日志**输出。

### 分支匹配与 dispatch
- **D-12:** **两阶段 dispatch**：Phase 3 引擎先在**所有接口**间按 method/path/priority/特异性选胜者 → 再在胜者接口的 `responses[]` 内选分支。
- **D-13:** 接口级 `priority` **保持 Phase 3 规则**（数字越小越优先 → 特异性 → uuid 字典序）。
- **D-14:** 分支间 tie-break：**条件特异性（加权计分）→ `responses[]` 列表顺序 → 分支 UUID 字典序**。
- **D-15:** 非默认分支**未配置任何 query/header/body 条件 = 匹配任意请求**（参与正常竞争；特异性最低）。
- **D-16:** `enabled=false` 的分支**跳过**；若所有非默认分支均不可用且无有效默认分支 → **走全局兜底链**（catchall mock → 全局设置 → Phase 2 固定 404 JSON）。
- **D-17:** `ANY` method 仍在**接口壳** `method` 字段（延续 Phase 3）。
- **D-18:** 引擎内部记录 **`endpointId` + `branchId`** 供 Phase 7 日志归因（本阶段无 UI）。
- **D-19:** 分支列表顺序即 `responses[]` 数组顺序；UI 支持**拖拽排序**。

### 响应配置（RESP-02/03/04）
- **D-20:** 每分支可配 **HTTP 状态码**，**默认 200**；校验范围 100–599；**Reason-Phrase 引擎自动生成**，用户不可配。
- **D-21:** **Content-Type 保留独立字段**（与 Phase 2/3 一致）；响应 Header 用**动态 key-value 行**（额外 header，不含 Content-Type 重复录入）。
- **D-22:** **允许空响应体**（204、纯 header 响应等）；204 + 有 body 等不一致仅**软提示**，不阻止保存。
- **D-23:** 响应 Header：**允许同名多行**（如多个 `Set-Cookie`）；**空 key 拒绝**；**完全相同的 key+value 重复行拒绝保存**。
- **D-24:** 响应体编辑继续 **TextArea**（Monaco 留 Phase 5）。
- **D-25:** 状态码 UI：**数字输入框 + 常用预设快捷**（200/201/400/401/404/500）。
- **D-26:** 接口列表新增 **「分支数」列**。

### 编辑 / 删除 / API（EP-02/03）
- **D-27:** **复用 720px→960px Drawer** 编辑（新建/编辑共用）；标题动态：**「新建接口」/「编辑接口」**。
- **D-28:** 列表行内 **编辑 + 删除图标**；删除接口 **`Modal.confirm` 二次确认**；`DELETE /api/endpoints/{id}` 成功返回 **204**。
- **D-29:** 删除分支：有显示名时确认，无名称直接删；至少保留 1 分支。
- **D-30:** **`PUT /api/endpoints/{id}`** 整包更新含完整 `responses[]`；成功返回**完整接口 + 新 version**。
- **D-31:** 列表 **`Switch` 快捷切换接口 enabled** → **`PATCH /api/endpoints/{id}`** 仅更新 `enabled`（不传完整体）。
- **D-32:** 乐观锁冲突（409 `@Version`）：**提示冲突并提供重新加载**。
- **D-33:** 未保存变更关闭 Drawer → **确认对话框**。
- **D-34:** 编辑时 **同 method+path 重复警告**（Phase 3 D-16）延续，**排除自身**。
- **D-35:** 保存校验失败 → **字段级错误**映射到 Drawer 对应区域（ProblemDetail → 表单字段）。

### 分支 UI 布局
- **D-36:** Drawer 结构：**顶部接口信息区**（method/path/priority/description/enabled）+ **下方侧栏分支区**（左：分支列表，右：选中分支详情）。
- **D-37:** Drawer 宽度 **960px**（用户未明确选择，按侧栏布局推荐值锁定）。
- **D-38:** 分支列表项展示：**显示名（未命名则「分支 N」）+ 状态码 Tag**；默认分支显示 **「默认」Tag**；设默认用侧栏 **单选按钮**。
- **D-39:** 分支详情内：**匹配 Tab**（Query / Header / Body，复用 Phase 3 模式）+ **响应子区**（status / Content-Type / Header 行 / body TextArea）。
- **D-40:** 「**+ 添加分支**」在侧栏底部；新建接口初始 **1 个默认分支**；支持 **「复制分支」**（含条件+响应）。
- **D-41:** 分支卡片头部 **Switch** 切换分支 `enabled`。

### 列表与搜索
- **D-42:** 搜索范围扩展：接口 **method / path / 接口描述** + **分支显示名**（前端过滤，延续 Phase 2 模式）。

### E2E 验收（Playwright）
- **D-43:** 必测旅程：**(1)** 新建多分支 → mock 面验证不同条件命中不同响应；**(2)** 编辑分支响应 → 立即验证；**(3)** 删除接口 → mock 面不再命中；**(4)** 列表 Switch 禁用 → mock 面不再命中。

### Claude's Discretion
- 分支特异性评分明细（body > header > query 加权 vs 纯条数——建议 body 条件权重更高，research 文档化 + 单测矩阵）。
- Drawer 960px 以下窄屏的侧栏折叠/堆叠响应式行为。
- 迁移合并时同 method+path 行的 `description` 合并策略（建议保留接口级最长非空描述，分支级保留各行原描述）。
- `IndexedRoute` / `RoutingTable` 重构细节（接口索引 + 分支内匹配器编译缓存）。
- 复制分支时新 UUID 生成与名称后缀（如「副本」）。
- PATCH enabled 的请求体形状（`{ "enabled": boolean }`）与 OpenAPI 描述。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 核心价值「配置即生效」、一接口多响应分支愿景
- `.planning/REQUIREMENTS.md` — EP-02/03、RESP-01/02/03 定义及 v1 边界
- `.planning/ROADMAP.md` §Phase 4 — 目标、三条成功标准、计划草图（04-01..03）

### 研究与陷阱
- `.planning/research/ARCHITECTURE.md` — 两阶段 dispatch、响应分支、RoutingTable 不可变快照、分支归因
- `.planning/research/PITFALLS.md` — 匹配歧义（Pitfall 6）、live reload 竞态（Pitfall 5）
- `.planning/research/STACK.md` — Ant Design、React 19、Jackson 3

### 前序阶段决策
- `.planning/phases/02-end-to-end-skeleton/02-CONTEXT.md` — MockConfig JSON 列、静态响应 D-01/D-02、RoutingTable + AtomicReference D-08、Drawer/AntD D-05
- `.planning/phases/03-multidimensional-matching/03-CONTEXT.md` — 匹配规则模型 D-18..26、priority D-13..17、Drawer+Tabs UI D-29..33、单静态响应边界声明
- `.planning/phases/03-multidimensional-matching/03-UI-SPEC.md` — Phase 3 视觉/交互基线；Phase 4 在其上扩展分支侧栏（edit/delete 原 deferred 到本阶段）

### 代码入口（scout）
- `src/main/java/com/mockboard/domain/MockConfig.java` — 扩展 `responses[]` 的 JSON 文档列
- `src/main/java/com/mockboard/domain/MockEndpoint.java` — 接口壳聚合根
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 快照重建；需改为两阶段分支选择
- `src/main/java/com/mockboard/engine/matching/IndexedRoute.java` — 当前 1:1 响应字段需演进
- `src/main/java/com/mockboard/admin/MockEndpointController.java` — 需增 PUT/DELETE/PATCH
- `mock-board-ui/src/components/CreateEndpointDrawer.tsx` — 扩展为新建/编辑 + 多分支侧栏
- `mock-board-ui/src/components/EndpointTable.tsx` — 增操作列、分支数列、enabled Switch

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MockConfig` record + `@JsonIgnoreProperties(ignoreUnknown = true)` — 追加 `responses[]` 前向兼容；旧顶层字段迁移后废弃读取。
- `QueryMatcher` / `HeaderMatcher` / body 匹配器链 — 分支级条件直接复用，编译逻辑从 endpoint 下沉到 branch。
- `CreateEndpointDrawer` — Phase 3 Drawer+Tabs 匹配编辑器；重构为顶部壳 + 侧栏分支 + 分支内匹配/响应子区。
- `EndpointTable` — 已有 method/path/priority/pathType 列；增 actions、branchCount、enabled Switch。
- `RouteRegistry.rebuild()` + `AtomicReference` — 保存/删除/PATCH 后触发；内部改为「接口索引 + 分支列表」结构。
- `MockEndpointController` — 已有 GET/POST；补 PUT/DELETE/PATCH；POST/PUT 接受 `responses[]`。

### Established Patterns
- **不可变快照发布**（Phase 2/3 D-08/D-34）：写库 → rebuild → 原子替换；读路径无锁。
- **Mock 平面 vs 管理平面**：mock 面响应不用 ProblemDetail；管理面 CRUD 用 ProblemDetail + OpenAPI。
- **JSON 列演进**：分支/响应字段进 `MockConfig.responses[]`，避免 Flyway 拆列。
- **AntD Form.List 动态行**：Query/Header 条件与响应 Header 行复用同一交互模式。
- **前端搜索前端过滤**（Phase 2 D-06）：扩展匹配字段含分支名。

### Integration Points
- `MockEndpointService` — create/update/delete/patchEnabled + 启动迁移 Job + rebuild 触发。
- `MockDispatchFilter` — 两阶段 match：选接口 → 选分支 → 写 status + headers + body。
- `mock-board-ui/src/api/endpoints.ts` — 增 updateEndpoint、deleteEndpoint、patchEnabled；类型增 `ResponseBranch`。
- Playwright E2E — 在 Phase 3 E2E 基线上追加四分支旅程（D-43）。

</code_context>

<specifics>
## Specific Ideas

- 用户选定全部 8 个灰区深入讨论（含补充的 UI 布局、API 形状、迁移、E2E、分支操作细节）。
- 数据模型明确选 **MockConfig.responses[] 内嵌**（非子表、非继续多行）。
- 迁移策略：**同 method+path 多行合并**为单接口多分支——对 Phase 3 已存在的重复 path 数据友好。
- UI 心智：**WireMock 式接口 + Mockoon 式多响应**，侧栏列表 + 详情编辑。
- Drawer 宽度两次跳过选择，按推荐 **960px** 锁定。

</specifics>

<deferred>
## Deferred Ideas

- **Handlebars 模板 / Faker / Monaco** — Phase 5（DYN-01/02）
- **故障注入（延迟/错误）** — Phase 6（FAULT-01）
- **调用日志 + 「为何命中」UI + dry-run** — Phase 7（LOG-01/02）；本阶段仅引擎内部记录 branchId
- **接口导入导出 / 克隆整个接口** — v1.x
- **高级 JSON 直编 MockConfig** — 非 v1 MVP
- **Reason-Phrase 用户自定义** — 非必要
- **multipart body 匹配** — 延续 Phase 3 延期

None beyond the above — discussion stayed within phase scope.

</deferred>

---

*Phase: 4-多响应分支与接口编辑*
*Context gathered: 2026-06-24*
