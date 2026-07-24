# Phase 5: 模板化动态响应 - Context

**Gathered:** 2026-06-29
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 4「一接口多分支 + 静态响应体」之上，让**分支级响应体**支持 **Handlebars 模板**：引用请求变量（path/query/header/body）、内置时间/uuid 函数与 **Datafaker 假数据**；管理 UI 在 `bodyMode=template` 时用 **Monaco**（Handlebars 语法高亮）替换 TextArea；引擎在 dispatch 时渲染模板，**编译结果按版本缓存**。覆盖 DYN-01、DYN-02。

**不在本阶段：** GraalJS 脚本化响应（v1.x DYN-03/04）、响应 Header 值模板化、状态码模板化、全局/catchall 兜底模板、Faker seed/locale 可配置、模板实时预览/试渲染 UI、完整 URL helper、JSON 渲染结果合法性校验、故障注入（Phase 6）、调用日志与归因 UI（Phase 7）。

</domain>

<decisions>
## Implementation Decisions

### 静态 vs 模板模式
- **D-01:** 每分支**显式切换**——响应体编辑器正上方 `Segmented`「静态 / 模板」；默认 **static**，兼容现有配置。
- **D-02:** 持久化字段 **`responses[].bodyMode`** 枚举 `static` | `template`；引擎按字段分支处理。
- **D-03:** Phase 4 已有 `body` **一律视为 static**（零迁移风险）；客户端省略 `bodyMode` 时服务端 **normalize 为 static**。
- **D-04:** **本阶段不做实时预览**——保存后调 mock 面验证（与 Phase 2–4 一致）。
- **D-05:** 用户在 static ↔ template 间切换时**保留同一 body 文本**；用户自行调整内容。
- **D-06:** **Content-Type 与 bodyMode 独立**——模板可输出 JSON/text/XML 等任意类型。
- **D-07:** 新建分支默认 **static**；复制分支**继承**源分支 `bodyMode`。

### 模板语法与 helper 集合
- **D-08:** 语法为 **Handlebars + Mockoon 风格 helper**（非 PROJECT.md 的 `${request.xxx}` 字面量）：`{{queryParam 'id'}}`、`{{header 'Authorization'}}`、`{{body '$.user.id'}}` 等。
- **D-09:** 根上下文**仅 helper 访问**，不暴露裸 `request` 对象（与 Mockoon 一致）。
- **D-10:** **v1 核心 helper 集：** `method`、`path`、`urlParam`、`queryParam`、`header`、`body`（含 JSONPath）、`now`、`date`、`uuid`、`faker`。
- **D-11:** **路径参数：** `/users/{id}` 命名段通过 **`{{urlParam 'id'}}`** 引用；值来自**本次 path 匹配结果**（非重新解析）；**URL 解码后**返回；支持**多命名段** `{a}/{b}`。
- **D-12:** **仅 `{param}` 命名路径段**支持 urlParam；**正则 / Ant 通配 path 不捕获** urlParam。
- **D-13:** **`{{body '$.path'}}`** 使用 **Jayway JSONPath**（与匹配侧一致）；`{{body}}` 返回解码后**原始 body 字符串**；JSONPath 在 Content-Type 为 JSON 且可解析时生效。
- **D-14:** **`{{header 'Name'}}`** 查找**大小写不敏感**（延续 Phase 3 header 匹配惯例）。
- **D-15:** **`{{queryParam 'tag'}}`** 同名多值取**第一个**；Phase 3 匹配仍为「任一满足」。
- **D-16:** **`{{path}}`** 为 **PathNormalizer 归一化后的 path**（无 query string）。
- **D-17:** **输出转义：** 需要原样插入时用 **`{{{...}}}`**（Handlebars triple-stash）；JSON 字段优先 `{{body '$.x'}}` 或 triple-stash。
- **D-18:** Drawer 内 **可折叠「模板 helper 速查」**面板（位于 Segmented 下方），含常用变量与 **Faker 示例**。

### 请求上下文与缺失行为
- **D-19:** **v1 不提供**完整 `{{url}}` helper——用 method + path + queryParam 组合。
- **D-20:** 模板渲染复用匹配侧 **同一 body 读取体积上限**；超限则 body helper 行为与缺失一致。
- **D-21:** 缺失的 query/header/urlParam/body 路径 → 返回**空字符串**（非保留 `{{...}}`、非 null 字面量）。

### Faker 与内置函数
- **D-22:** Faker 语法 **`{{faker 'name.fullName'}}`** / `{{faker 'internet.email'}}`（Mockoon 点路径风格，映射 Datafaker）。
- **D-23:** v1 开放 **常用 provider 子集：** name、internet、phone、address、date、number、lorem、uuid（**provider 白名单**——非法路径视为渲染错误）。
- **D-24:** **默认 locale zh_CN**；**v1 不支持 seed**（每次请求随机）。
- **D-25:** 非 Faker 内置：**`{{now}}`** → ISO-8601 **UTC** 日期时间；**`{{date}}`** → `YYYY-MM-DD`；**`{{uuid}}`** → 标准 UUID v4 字符串；v1 **固定 UTC**。
- **D-26:** **无效 faker 路径 = 模板渲染错误**（与语法错误同等）。
- **D-27:** **bodyMode=static** 时**不解析 `{{`**——含 faker 的文本原样返回。

### Monaco 模板编辑器
- **D-28:** **仅 bodyMode=template** 使用 Monaco；**static 继续 AntD `Input.TextArea`**（rows=6）。
- **D-29:** template 模式 Monaco 语言为 **Handlebars** 语法高亮；static 按 Content-Type 选 JSON 或纯 text（仍 TextArea）。
- **D-30:** Monaco 默认高度 **~10 行、可拖拽增高**；主题 **跟随 Ant Design 浅色**。
- **D-31:** **动态 import 懒加载** Monaco（首次进入 template 编辑时）。
- **D-32:** 内置**少量 snippet**（queryParam、body JSONPath、faker name 等）；不要求完整 helper 自动补全。

### 分支 UI 标识
- **D-33:** 侧栏分支列表项：`bodyMode=template` 时显示 **「模板」Tag**（**geekblue/紫色**系），与「默认」Tag、状态码 Tag 并列。

### 错误处理与编译缓存
- **D-34:** 运行时渲染失败 → mock 面 **HTTP 500** + JSON `{"error":"template render failed","message":"..."}`；**详细堆栈仅服务端日志**。
- **D-35:** **保存时编译模板**；语法/编译错误 **阻止保存** + 字段级错误映射到对应分支（**400 ProblemDetail**，detail 含 **branchId**）。
- **D-36:** **编译缓存**位于引擎层单例 `TemplateRenderService`（Caffeine 或 ConcurrentHashMap）；缓存 key = **endpointId + branchId + body 内容 hash + endpoint @Version**。
- **D-37:** **`RouteRegistry.rebuild()`** 时按变更 endpoint **增量失效**相关缓存项。
- **D-38:** **dispatch 命中后、写响应前**渲染；注入本次 `MatchRequest` + **path 捕获参数**；**bodyMode=static 完全跳过** Handlebars 管线。
- **D-39:** 单次渲染 **~1s 超时**，超时按渲染失败 500 处理。

### 模板化范围
- **D-40:** **仅分支响应体**可模板化；**响应 Header 值与 Content-Type 保持静态字面量**；**HTTP 状态码始终静态**。
- **D-41:** **全局兜底 / catchall mock** 响应体本阶段仍 **static**。
- **D-42:** **不校验**渲染结果是否为合法 JSON——用户负责模板输出形状。

### Admin API / OpenAPI
- **D-43:** **`responses[].bodyMode`** 随 POST/PUT 整包提交；OpenAPI 文档化 enum + **模板 body 示例**。

### 限制与安全
- **D-44:** 模板源码沿用 body **1MB** 上限（`MockConfig` `@Size`）。
- **D-45:** **仅注册自定义 helper** + Handlebars 安全子集；**禁用 partial / block 等高级特性**（防模板注入，对齐 PITFALLS.md）。

### E2E 验收（Playwright）
- **D-46:** 四条核心旅程：**(1)** 建 template 分支 echo query **(2)** faker 字段存在 **(3)** urlParam echo **(4)** 改模板立即生效。
- **D-47:** UI 测：**切换 template 模式 + Monaco 可见 + 保存成功**。
- **D-48:** 测 **无效模板保存被阻止**；保留 **一条 static 分支回归**（不破坏 Phase 4）。

### 测试分层
- **D-49:** 后端 **每个 helper JUnit 参数化单测** + `BranchDispatchIT` 集成 + Playwright E2E。

### Claude's Discretion
- Path 匹配器向 `MatchResult` 传递 **捕获的 urlParam map** 的具体结构与 `IndexedRoute` 改动细节。
- `TemplateRenderService` 缓存实现（Caffeine vs ConcurrentHashMap）与增量失效粒度。
- Monaco Handlebars 语言定义/注册方式（自定义 grammar vs 通用 text+高亮规则）。
- ProblemDetail 字段映射到 Drawer 分支区域的 UX 细节。
- `{{faker}}` Mockoon 路径 → Datafaker provider 的映射表与单测矩阵。
- 渲染超时在中断虚拟线程上的实现方式（`Future.get(timeout)` / `ExecutorService`）。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 模板 + 脚本双轨愿景；Mockoon 模板/Faker 借鉴
- `.planning/REQUIREMENTS.md` — DYN-01、DYN-02 定义
- `.planning/ROADMAP.md` §Phase 5 — 目标、三条成功标准、计划草图（05-01..03）

### 研究与陷阱
- `.planning/research/STACK.md` — Handlebars.java 4.5.1、Datafaker 2.5.4、Monaco、JsonPath 3.x
- `.planning/research/ARCHITECTURE.md` — Response pipeline STATIC | TEMPLATE | SCRIPT；编译产物缓存 keyed by version
- `.planning/research/PITFALLS.md` — Pitfall 5（live reload 缓存失效）、模板注入/SSRF 防护
- `.planning/research/FEATURES.md` — Request Context 模型、模板+Faker MVP 表

### 前序阶段决策
- `.planning/phases/02-end-to-end-skeleton/02-CONTEXT.md` — TextArea 留 Phase 5（D-07）、不可变快照（D-08）
- `.planning/phases/03-multidimensional-matching/03-CONTEXT.md` — path 归一化（D-05）、body 缓冲上限（D-25）、路径变量捕获延期（D-03）
- `.planning/phases/04-multi-response-branches/04-CONTEXT.md` — `responses[]` 模型（D-01..11）、TextArea body（D-24）、两阶段 dispatch（D-12..18）、Drawer 960px（D-36..41）

### 代码入口（scout）
- `src/main/java/com/mockboard/domain/MockConfig.java` — `ResponseBranch` 扩展 `bodyMode`
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — dispatch 写响应前插入模板渲染
- `src/main/java/com/mockboard/engine/matching/MatchRequest.java` — 模板上下文数据源
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — rebuild 触发缓存失效
- `src/main/java/com/mockboard/admin/MockEndpointController.java` — 保存时模板编译校验
- `mock-board-ui/src/components/EndpointDrawer.tsx` — Segmented bodyMode + Monaco + 速查面板
- `pom.xml` — 待增 handlebars 4.5.1、datafaker 2.5.4；前端待增 `@monaco-editor/react`

### 外部参考（概念）
- Mockoon templating helpers — mockoon.com/docs（borrowed concept per FEATURES.md）
- Handlebars.java — github.com/jknack/handlebars.java

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MockConfig.ResponseBranch` — 已有 `body`/`contentType`/`statusCode`/`headers`；追加 `bodyMode` 字段即可。
- `MatchRequest` + `RequestBodyReader.BodySnapshot` — 模板 helper 的 query/header/body 数据源。
- `MockDispatchFilter` — 命中后 `writeResponse(status, body, contentType, headers)`；在 static/template 分支间插入渲染调用。
- `RouteRegistry.rebuild()` + `AtomicReference` — 保存后即时生效；rebuild 钩子用于模板缓存失效。
- `EndpointDrawer` — Phase 4 分支侧栏 + 响应子区；`Input.TextArea` 在 `responses[n].body`（~881 行）替换为条件渲染 Monaco。
- Jayway JsonPath 3.x — 已用于 body 匹配；复用于 `{{body '$.path'}}` helper。

### Established Patterns
- **不可变快照发布**（Phase 2–4）：写库 → rebuild → 原子替换；模板编译缓存须随 version 失效（Pitfall 5）。
- **JSON 列演进**：`bodyMode` 进 `responses[]`，无需 Flyway 拆列。
- **Mock 平面 vs 管理平面**：模板运行时错误走 mock 面 500 JSON；保存校验走 ProblemDetail 400。
- **AntD Form.List + Drawer 960px** — 延续 Phase 4 布局，仅扩展响应体编辑区。

### Integration Points
- 新增 `com.mockboard.engine.template` 包：`TemplateRenderService`、Handlebars 配置、helper 注册、编译缓存。
- Path 匹配层须向 dispatch 传递 **urlParam 捕获 map**（Phase 3 仅匹配不捕获，本阶段补齐）。
- `BranchConfigValidator` / `MockEndpointService` — 保存路径增加 template 编译校验。
- `mock-board-ui/package.json` — `@monaco-editor/react` 懒加载；Vitest 测 Segmented/Monaco 挂载；Playwright `e2e/branches.spec.ts` 或新 `e2e/templates.spec.ts`。

</code_context>

<specifics>
## Specific Ideas

- 用户选定全部初始 7 个灰区 + 5 个补充灰区 + 4 个收尾灰区，偏好 **Mockoon 心智**（helper 语法、faker 路径）而非 PROJECT.md 的 `${request.xxx}` 表述。
- 显式 **static/template 切换**而非自动检测——降低误渲染风险、兼容存量静态 JSON。
- **zh_CN Faker** 默认贴合团队中文环境；seed 复杂度留后续。
- Monaco **仅 template 模式**加载——控制包体积；static 保持轻量 TextArea。
- 测试要求 **helper 单测矩阵**——模板逻辑可回归、不全靠 E2E。

</specifics>

<deferred>
## Deferred Ideas

- **GraalJS 脚本化响应 + 沙箱** — v1.x DYN-03/04（Phase 5 仅 Handlebars）
- **响应 Header 值 / Content-Type / 状态码模板化**
- **全局兜底 / catchall 模板模式**
- **Faker seed / locale 全局可配**
- **`{{url}}` 完整请求 URL helper**
- **模板实时预览 / dry-run 试渲染 UI**
- **保存或运行时校验渲染结果为合法 JSON**
- **正则 path 命名捕获组 → urlParam**
- **调用日志展示模板渲染错误详情** — Phase 7

None beyond the above — discussion stayed within phase scope.

</deferred>

---

*Phase: 5-模板化动态响应*
*Context gathered: 2026-06-29*
