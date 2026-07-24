# Phase 12: OpenAPI 批量导入 - Context

**Gathered:** 2026-07-24
**Status:** Ready for planning

<domain>
## Phase Boundary

用户上传或粘贴 OpenAPI 3.x（JSON/YAML），系统解析 operations，用户勾选后批量生成可编辑的 Mock 端点草稿；写入 DB 后经 `registry.rebuild()` 即时生效，与手动创建的端点无差别可编辑。不支持的特性（callbacks、webhooks、非 HTTP）跳过并明确提示。

覆盖需求：**OAS-01**～**OAS-05**。

**不在本阶段：** OpenAPI 导出、Swagger 2.0 兼容导入、管理面认证/RBAC、代理录制、有状态 Mock、非 REST 协议。

</domain>

<decisions>
## Implementation Decisions

### UI 入口与导入流程
- **D-01:** 独立侧栏页 **「OpenAPI 导入」**，与「配置迁移」并列（非整页塞进端点列表，不作为迁移页 Tab）。
- **D-02:** **两阶段 API**：解析预览 → 勾选提交（对齐 IMEX preview/commit）。
- **D-03:** 输入支持 **上传文件 + 粘贴**，Tab 切换；接受 `.json` / `.yaml` / `.yml`。
- **D-04:** 导入成功后 **留在 OpenAPI 页**，展示页内成功摘要（新增/覆盖/跳过等计数）；不自动跳转端点列表；须使端点列表缓存可刷新。
- **D-05:** 预览中 operations **默认全选**。
- **D-06:** 预览列表按 OpenAPI **`tags` 分组**；无 tag 归「未分组」；支持整组勾选。
- **D-07:** **忽略 `servers`**，path 原样写入 Mock（不拼绝对 URL / server path 前缀）。
- **D-08:** 预览表列：**method、path、operationId（可空）、将生成的状态码摘要**。

### 草稿生成策略
- **D-09:** 每个 response **status 对应一个响应分支**；**2xx 优先 200** 标为 `default` 分支。
- **D-10:** 示例 body：**`example` / `examples` 优先**；否则从 schema 生成占位 JSON。
- **D-11:** 生成 body 的 `bodyMode` **一律 `static`**（用户后续可在编辑页切模板/脚本）。
- **D-12:** OpenAPI path 参数 **原样保留 `{param}`**（对齐现有 Spring PathPattern）；**不**自动生成 query/header 匹配规则。

### 与已有端点冲突
- **D-13:** method+path 已存在时 **默认跳过**；预览中可改为覆盖。
- **D-14:** 冲突在同行呈现：标「已存在」+ 动作下拉 **跳过 / 覆盖**（不做「新建」——同 method+path 不能并存）。
- **D-15:** 「覆盖」= **整包替换该端点 config，保留原 UUID**。
- **D-16:** 提交写库失败时 **整批事务回滚**（对齐 IMEX D-10）。

### 跳过提示与解析失败
- **D-17:** 不支持特性：预览页顶部 **汇总 Alert + 可展开逐条列表**（OAS-05）。
- **D-18:** 非法 JSON/YAML 或非 OpenAPI 文档：**整份拒收**，ProblemDetail 说明原因，**不进入预览**。
- **D-19:** 仅支持 **OpenAPI 3.0.x / 3.1.x**；**Swagger 2.0 明确拒收并提示**。
- **D-20:** 上传体积上限 **复用** `mock.imex.max-bytes`（默认 10 MiB）。

### 即时生效与测试门槛
- **D-21:** 导入提交成功后调用既有 **`registry.rebuild()`**（或等价）路径，mock 平面立即生效（LIVE-01）。
- **D-22:** 遵循 `.cursor/rules/automated-testing.mdc`：同变更交付测试。至少覆盖——解析 3.x JSON/YAML；勾选生成；冲突跳过/覆盖；不支持特性提示；样例 OpenAPI → 生成 → HTTP 命中。Playwright 覆盖至少一条「上传/粘贴 → 勾选 → 导入 → 调用验证」旅程。

### Claude's Discretion
- admin API 路径形状（如 `/api/openapi/preview|import`）与 preview 会话/临时文档是否落盘。
- schema→占位 JSON 的精确生成规则（`$ref` 展开深度、循环引用、`additionalProperties` 等）——须稳定可测。
- 无 responses / 仅 default response 时的分支兜底（status/body）。
- 侧栏 Menu 图标与相对「配置迁移」的排序；路由 path（如 `/openapi`）。
- 成功摘要字段粒度；YAML 解析库选型（研究阶段定）。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — OAS-01～OAS-05；Out of Scope「OpenAPI 导出（仅 import）」
- `.planning/ROADMAP.md` §Phase 12 — 目标与六条成功标准；UI hint: yes
- `.planning/PROJECT.md` — 核心价值（配置即生效）、v2.0 OpenAPI import 目标
- `.planning/STATE.md` — 当前里程碑；Phase 11 完成后焦点为本阶段

### Prior phase context
- `.planning/phases/11-config-import-export/11-CONTEXT.md` — 两阶段 preview/commit、上传+粘贴、成功留页、整批回滚、`registry.rebuild()`、独立迁移页模式
- `.planning/phases/10-extended-faults/10-CONTEXT.md` — `faultMode` 等字段；导入草稿默认无扩展故障即可
- `.planning/phases/09-graaljs/09-CONTEXT.md` — `bodyMode=script`；本阶段生成一律 static
- `.planning/milestones/v1.0-phases/02-end-to-end-skeleton/` — 端点 CRUD 与 admin `/api` 前缀
- `.planning/milestones/v1.0-phases/04-multi-response-branches/` — `responses[]` 多分支模型

### Implementation touchpoints
- `src/main/java/com/mockboard/admin/ImportExportController.java` — preview/commit 两阶段参考
- `src/main/java/com/mockboard/admin/ImexProperties.java` — `mock.imex.max-bytes`（本阶段复用）
- `src/main/java/com/mockboard/admin/MockEndpointService.java` — 写后 `registry.rebuild()`
- `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` — ProblemDetail 错误形态
- `src/main/java/com/mockboard/domain/MockConfig.java` — `ResponseBranch` / `bodyMode`
- `src/main/java/com/mockboard/engine/matching/PathPatternClassifier.java` — `{param}` PathPattern
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 导入后即时生效
- `mock-board-ui/src/components/ConfigMigrationPage.tsx` — 上传/粘贴 Tab、成功摘要 UX 参考
- `mock-board-ui/src/api/imex.ts` — Result union + ProblemDetail 客户端模式
- `mock-board-ui/src/App.tsx` — 侧栏 Menu + Routes（新增 OpenAPI 入口）

### Testing & conventions
- `.cursor/rules/automated-testing.mdc` — 新功能同变更交付自动化测试
- `CONVENTIONS.md` — 分层测试与 Definition of Done（若仓库根存在）

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`ImportExportController` + preview/commit**：OpenAPI 两阶段 API 可镜像该契约形状。
- **`ImexProperties.maxBytes`**：载荷上限复用，避免第二套配置。
- **`MockEndpointService` + `RouteRegistry.rebuild()`**：导入写库后必须走同一即时生效路径。
- **`ConfigMigrationPage` / `imex.ts`**：上传+粘贴、Alert、ProblemDetail、成功计数摘要的 UI/客户端模式。
- **`PathPatternClassifier`**：OpenAPI `{id}` 与引擎 PARAM 路径已对齐，无需转换语法。

### Established Patterns
- Admin 面 `/api/*`；错误 RFC 7807 ProblemDetail；UI 中文文案 + Ant Design。
- 无管理面认证（v2.0）——OpenAPI 导入同为开放 admin API。
- 端点唯一性按 method+path；冲突处理参考 IMEX，但动作仅跳过/覆盖。

### Integration Points
- 新 admin 控制器（或包）提供 openapi preview / import（commit）。
- 新页面组件（如 `OpenApiImportPage`）+ `api/openapi.ts` 客户端。
- `App.tsx` 增加侧栏项与 Route；导入成功后失效/刷新端点列表查询。

</code_context>

<specifics>
## Specific Ideas

- 侧栏文案固定为 **「OpenAPI 导入」**。
- 冲突标签文案 **「已存在」**；动作仅 **跳过 / 覆盖**。
- Swagger 2.0 拒收时提示应可理解（可建议用户转换为 OpenAPI 3）。

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope

- OpenAPI **导出** — 已在 REQUIREMENTS Out of Scope；可用 IMEX JSON 覆盖
- Swagger 2.0 兼容导入 — 明确不做
- 应用 `servers` path 前缀 — 用户选择忽略；若未来需要可单独立项

</deferred>

---

*Phase: 12-OpenAPI 批量导入*
*Context gathered: 2026-07-24*
