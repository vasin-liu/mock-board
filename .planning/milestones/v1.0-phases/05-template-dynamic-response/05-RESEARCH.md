# Phase 5: 模板化动态响应 - Research

**Researched:** 2026-06-29
**Domain:** Handlebars.java template rendering + Datafaker helpers + Monaco template editor on existing Spring Boot 4.1 mock dispatch spine
**Confidence:** HIGH (integration points and Phase 4 spine verified in codebase; Handlebars/Datafaker/PathPattern APIs cited from official docs; Maven Central index lag on 4.5.1/2.5.4 is MEDIUM)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### 静态 vs 模板模式
- **D-01:** 每分支**显式切换**——响应体编辑器正上方 `Segmented`「静态 / 模板」；默认 **static**，兼容现有配置。
- **D-02:** 持久化字段 **`responses[].bodyMode`** 枚举 `static` | `template`；引擎按字段分支处理。
- **D-03:** Phase 4 已有 `body` **一律视为 static**（零迁移风险）；客户端省略 `bodyMode` 时服务端 **normalize 为 static**。
- **D-04:** **本阶段不做实时预览**——保存后调 mock 面验证（与 Phase 2–4 一致）。
- **D-05:** 用户在 static ↔ template 间切换时**保留同一 body 文本**；用户自行调整内容。
- **D-06:** **Content-Type 与 bodyMode 独立**——模板可输出 JSON/text/XML 等任意类型。
- **D-07:** 新建分支默认 **static**；复制分支**继承**源分支 `bodyMode`。

#### 模板语法与 helper 集合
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

#### 请求上下文与缺失行为
- **D-19:** **v1 不提供**完整 `{{url}}` helper——用 method + path + queryParam 组合。
- **D-20:** 模板渲染复用匹配侧 **同一 body 读取体积上限**；超限则 body helper 行为与缺失一致。
- **D-21:** 缺失的 query/header/urlParam/body 路径 → 返回**空字符串**（非保留 `{{...}}`、非 null 字面量）。

#### Faker 与内置函数
- **D-22:** Faker 语法 **`{{faker 'name.fullName'}}`** / `{{faker 'internet.email'}}`（Mockoon 点路径风格，映射 Datafaker）。
- **D-23:** v1 开放 **常用 provider 子集：** name、internet、phone、address、date、number、lorem、uuid（**provider 白名单**——非法路径视为渲染错误）。
- **D-24:** **默认 locale zh_CN**；**v1 不支持 seed**（每次请求随机）。
- **D-25:** 非 Faker 内置：**`{{now}}`** → ISO-8601 **UTC** 日期时间；**`{{date}}`** → `YYYY-MM-DD`；**`{{uuid}}`** → 标准 UUID v4 字符串；v1 **固定 UTC**。
- **D-26:** **无效 faker 路径 = 模板渲染错误**（与语法错误同等）。
- **D-27:** **bodyMode=static** 时**不解析 `{{`**——含 faker 的文本原样返回。

#### Monaco 模板编辑器
- **D-28:** **仅 bodyMode=template** 使用 Monaco；**static 继续 AntD `Input.TextArea`**（rows=6）。
- **D-29:** template 模式 Monaco 语言为 **Handlebars** 语法高亮；static 按 Content-Type 选 JSON 或纯 text（仍 TextArea）。
- **D-30:** Monaco 默认高度 **~10 行、可拖拽增高**；主题 **跟随 Ant Design 浅色**。
- **D-31:** **动态 import 懒加载** Monaco（首次进入 template 编辑时）。
- **D-32:** 内置**少量 snippet**（queryParam、body JSONPath、faker name 等）；不要求完整 helper 自动补全。

#### 分支 UI 标识
- **D-33:** 侧栏分支列表项：`bodyMode=template` 时显示 **「模板」Tag**（**geekblue/紫色**系），与「默认」Tag、状态码 Tag 并列。

#### 错误处理与编译缓存
- **D-34:** 运行时渲染失败 → mock 面 **HTTP 500** + JSON `{"error":"template render failed","message":"..."}`；**详细堆栈仅服务端日志**。
- **D-35:** **保存时编译模板**；语法/编译错误 **阻止保存** + 字段级错误映射到对应分支（**400 ProblemDetail**，detail 含 **branchId**）。
- **D-36:** **编译缓存**位于引擎层单例 `TemplateRenderService`（Caffeine 或 ConcurrentHashMap）；缓存 key = **endpointId + branchId + body 内容 hash + endpoint @Version**。
- **D-37:** **`RouteRegistry.rebuild()`** 时按变更 endpoint **增量失效**相关缓存项。
- **D-38:** **dispatch 命中后、写响应前**渲染；注入本次 `MatchRequest` + **path 捕获参数**；**bodyMode=static 完全跳过** Handlebars 管线。
- **D-39:** 单次渲染 **~1s 超时**，超时按渲染失败 500 处理。

#### 模板化范围
- **D-40:** **仅分支响应体**可模板化；**响应 Header 值与 Content-Type 保持静态字面量**；**HTTP 状态码始终静态**。
- **D-41:** **全局兜底 / catchall mock** 响应体本阶段仍 **static**。
- **D-42:** **不校验**渲染结果是否为合法 JSON——用户负责模板输出形状。

#### Admin API / OpenAPI
- **D-43:** **`responses[].bodyMode`** 随 POST/PUT 整包提交；OpenAPI 文档化 enum + **模板 body 示例**。

#### 限制与安全
- **D-44:** 模板源码沿用 body **1MB** 上限（`MockConfig` `@Size`）。
- **D-45:** **仅注册自定义 helper** + Handlebars 安全子集；**禁用 partial / block 等高级特性**（防模板注入，对齐 PITFALLS.md）。

#### E2E 验收（Playwright）
- **D-46:** 四条核心旅程：**(1)** 建 template 分支 echo query **(2)** faker 字段存在 **(3)** urlParam echo **(4)** 改模板立即生效。
- **D-47:** UI 测：**切换 template 模式 + Monaco 可见 + 保存成功**。
- **D-48:** 测 **无效模板保存被阻止**；保留 **一条 static 分支回归**（不破坏 Phase 4）。

#### 测试分层
- **D-49:** 后端 **每个 helper JUnit 参数化单测** + `BranchDispatchIT` 集成 + Playwright E2E。

### Claude's Discretion
- Path 匹配器向 `MatchResult` 传递 **捕获的 urlParam map** 的具体结构与 `IndexedRoute` 改动细节。
- ~~`TemplateRenderService` 缓存实现（Caffeine vs ConcurrentHashMap）~~ — **RESOLVED: Caffeine** (see Open Questions).
- Monaco Handlebars 语言定义/注册方式（自定义 grammar vs 通用 text+高亮规则）。
- ~~ProblemDetail 字段映射到 Drawer 分支区域的 UX 细节~~ — **RESOLVED: setProperty("branchId")** (see Open Questions).
- `{{faker}}` Mockoon 路径 → Datafaker provider 的映射表与单测矩阵。
- 渲染超时在中断虚拟线程上的实现方式（`Future.get(timeout)` / `ExecutorService`）。

### Deferred Ideas (OUT OF SCOPE)
- **GraalJS 脚本化响应 + 沙箱** — v1.x DYN-03/04（Phase 5 仅 Handlebars）
- **响应 Header 值 / Content-Type / 状态码模板化**
- **全局兜底 / catchall 模板模式**
- **Faker seed / locale 全局可配**
- **`{{url}}` 完整请求 URL helper**
- **模板实时预览 / dry-run 试渲染 UI**
- **保存或运行时校验渲染结果为合法 JSON**
- **正则 path 命名捕获组 → urlParam**
- **调用日志展示模板渲染错误详情** — Phase 7
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| DYN-01 | 模板化响应可引用请求变量（path/query/header/body） | Mockoon-style helpers on `TemplateContext` built from `MatchRequest` + `urlParam` map from `PathPattern.matchAndExtract`; dispatch-time render in `MockDispatchFilter` |
| DYN-02 | 模板支持内置函数与假数据（Faker）生成 | `now`/`date`/`uuid` helpers + `{{faker 'provider.method'}}` mapped to Datafaker 2.5.4 with zh_CN locale and provider whitelist |
</phase_requirements>

## Summary

Phase 5 adds a **second body pipeline** beside Phase 4's static branch responses: when `responses[].bodyMode === "template"`, the stored `body` string is a Handlebars template compiled at **save time** and rendered at **dispatch time** using the same normalized request snapshot the matcher already consumes (`MatchRequest` + newly captured path variables). Static branches are unchanged — `bodyMode` defaults to `static`, existing configs need no migration, and literal `{{...}}` in static bodies is never interpreted (D-03/D-27).

The engine work splits cleanly into three vertical slices aligned with ROADMAP 05-01..03: (1) **`com.mockboard.engine.template`** — `TemplateRenderService`, helper registry, compile cache keyed by endpoint version; (2) **path variable capture** — extend Stage-1 path match to extract `{param}` values via Spring `PathPattern.matchAndExtract` and thread them through `MatchResult`; (3) **admin UI** — `Segmented` static/template above the response body editor, lazy Monaco for template mode, helper cheat-sheet panel, and branch-list「模板」tag. Save-path validation compiles every template branch before persist; runtime failures return mock-plane 500 JSON without stack traces.

**Primary recommendation:** Add `bodyMode` to `MockConfig.ResponseBranch`; implement `TemplateRenderService` with **save-time `compileInline` + dispatch-time `Template.apply(emptyContext)`** (helpers-only context per D-09); capture urlParams in `RoutingTable` Stage 1; hook render into `MockDispatchFilter` between match and `writeResponse`; extend `RouteRegistry.rebuild()` to invalidate template cache by endpoint id + version; add `@monaco-editor/react` with dynamic import and `language="handlebars"` (or `html` fallback).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `bodyMode` persistence & save-time compile validation | API / Backend (admin) | Browser (form submit) | Admin plane owns config correctness before DB write (D-35) |
| Handlebars compile cache | API / Backend (engine singleton) | — | Compiled templates are server-side artifacts; must invalidate on version bump (D-36/D-37, Pitfall 5) |
| Template runtime render | API / Backend (mock dispatch) | — | Mock plane produces HTTP body; must not run in browser (D-38) |
| Path `{param}` capture for `urlParam` | API / Backend (matching engine) | — | Capture is property of the winning endpoint's path match, not UI |
| Request variable helpers (query/header/body) | API / Backend (template helpers) | — | Read from `MatchRequest` / `BodySnapshot` already built in `MockDispatchFilter` |
| Faker / now / uuid helpers | API / Backend (template helpers) | — | Datafaker runs JVM-side; locale fixed zh_CN (D-24) |
| Segmented static/template + Monaco editor | Browser / Client | — | Editing UX only; no client-side render (D-04) |
| Template helper cheat-sheet | Browser / Client | — | Static documentation panel (D-18) |
| E2E template journeys | Browser (Playwright) + API | — | Validates full config-is-live loop (D-46–D-48) |

## Project Constraints (from CLAUDE.md)

- **Stack:** JDK 21 + Spring Boot 4.1.0, Spring MVC (not WebFlux), Jackson 3, Jayway JsonPath 3.0.0 — reuse existing `JsonPathConfig` for `{{body '$.path'}}` [VERIFIED: codebase `JsonPathConfig.java`]
- **Template engine:** Handlebars.java 4.5.1 (locked by STACK.md / CONTEXT) — not Pebble, not SpEL
- **Faker:** Datafaker 2.5.4 — not abandoned JavaFaker
- **UI:** React 19 + Ant Design 6 + Vite 8; Monaco via `@monaco-editor/react` 4.x
- **Testing:** All new features require automated tests — backend JUnit `*Test` + `*IT`, frontend Vitest/RTL + Playwright (`.cursor/rules/automated-testing.mdc`)
- **Storage:** `bodyMode` evolves inside `responses[]` JSON document — no Flyway column split (Phase 4 pattern)
- **Core value:** Save → rebuild → instantly callable; template cache must follow immutable snapshot + version keys (Pitfall 5)

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Handlebars.java (`com.github.jknack:handlebars`) | **4.5.1** (project pin) | Compile/render branch response templates | Locked decision; Mockoon-parity helper model; logic-light vs scripting (STACK.md, D-08) [CITED: jknack.github.io/handlebars.java] |
| Datafaker (`net.datafaker:datafaker`) | **2.5.4** | `{{faker 'name.fullName'}}` etc. | Maintained JavaFaker successor; zh_CN locale support [CITED: datafaker.net/getting-started] |
| Jayway JsonPath | 3.0.0 (already in pom) | `{{body '$.path'}}` extraction | Same provider stack as body matching [VERIFIED: `pom.xml`, `JsonPathConfig.java`] |
| `@monaco-editor/react` | **4.7.0** (npm, 2025-11) | Template body editor with syntax highlight | Standard React binding; lazy-load friendly (D-31) [VERIFIED: npm registry `npm view @monaco-editor/react version`] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Caffeine (`com.github.ben-manes.caffeine:caffeine`) | BOM or 3.x | Template compile cache with bounded size + per-key eviction | **Recommended** over raw `ConcurrentHashMap` for D-36/D-37; optional — CHM acceptable per discretion |
| `monaco-editor` (peer) | auto via `@monaco-editor/react` | Handlebars grammar / snippets | Bundled by monaco-react; register snippets in editor `onMount` (D-32) |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Handlebars.java 4.5.1 | Pebble 4.x | **Out of scope** — CONTEXT locks Handlebars + Mockoon helpers |
| Caffeine cache | `ConcurrentHashMap` + manual invalidation | CHM simpler, no new dep; Caffeine gives bounded memory + cleaner eviction hooks |
| Monaco `handlebars` language | `html` or `plaintext` | Handlebars TM grammar exists in Monaco ecosystem; fallback `html` acceptable per discretion (D-29) |
| `PathPattern.matchAndExtract` | Re-parse path with regex | **Don't** — must use same compiled matcher as `PathMatcher` (D-11) |

**Installation:**

```xml
<!-- pom.xml — NOT Spring BOM-managed -->
<dependency>
  <groupId>com.github.jknack</groupId>
  <artifactId>handlebars</artifactId>
  <version>4.5.1</version>
</dependency>
<dependency>
  <groupId>net.datafaker</groupId>
  <artifactId>datafaker</artifactId>
  <version>2.5.4</version>
</dependency>
<!-- Optional cache -->
<dependency>
  <groupId>com.github.ben-manes.caffeine</groupId>
  <artifactId>caffeine</artifactId>
</dependency>
```

```bash
cd mock-board-ui
npm install @monaco-editor/react
```

**Version verification note:** `npm view @monaco-editor/react` → **4.7.0** [VERIFIED: npm registry]. Maven Central search index returned `handlebars` **4.4.0** / `datafaker` **2.4.3** as `latestVersion` at query time — project STACK.md and CONTEXT pin **4.5.1 / 2.5.4** [CITED: STACK.md, datafaker.net]. Planner should run `mvn dependency:get -Dartifact=...:4.5.1` on JDK 21 toolchain before locking coordinates.

## Package Legitimacy Audit

> `gsd-tools query package-legitimacy` not available in this environment. Manual audit from registry metadata + known upstream repos.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| `com.github.jknack:handlebars` | Maven Central | ~10+ yrs | High (53 versions) | github.com/jknack/handlebars.java | OK | Approved |
| `net.datafaker:datafaker` | Maven Central | ~4 yrs | High | github.com/datafaker-net/datafaker | OK | Approved |
| `@monaco-editor/react` | npm | ~6 yrs | High | github.com/suren-atoyan/monaco-react | OK | Approved |
| `com.github.ben-manes.caffeine:caffeine` | Maven Central | ~8 yrs | Very high | github.com/ben-manes/caffeine | OK | Approved (optional) |

**Packages removed due to SLOP verdict:** none

**Packages flagged as suspicious [SUS]:** none

**postinstall scripts:** `@monaco-editor/react` — none [VERIFIED: `npm view @monaco-editor/react scripts.postinstall`]

## Architecture Patterns

### System Architecture Diagram

```
[Admin UI — EndpointDrawer]
    Segmented static|template → body field (TextArea | lazy Monaco)
    POST/PUT /api/endpoints  { responses[].bodyMode, body, ... }
         ↓
[MockEndpointService] ──validate──► [TemplateRenderService.compile]  (D-35: fail → 400 + branchId)
         ↓ persist + @Version bump
[RouteRegistry.rebuild()] ──► [TemplateRenderService.invalidate(endpointIds)]
         ↓ AtomicReference.set(RoutingTable)

[Mock plane request]
         ↓
[MockDispatchFilter] → read body → MatchRequest
         ↓
[RoutingTable.match] Stage1 PathMatcher + matchAndExtract → urlParams
         ↓ MatchResult(branch body, bodyMode, ...)
    if bodyMode==static → writeResponse(raw body)     (D-27)
    if bodyMode==template → TemplateRenderService.render(context, cacheKey)
         ↓ (≤1s timeout, D-39)
    writeResponse(rendered body)  |  500 {"error":"template render failed",...}  (D-34)
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── engine/template/
│   ├── TemplateRenderService.java      # compile, cache, render, invalidate
│   ├── TemplateCompileException.java   # save-time errors → 400
│   ├── TemplateRenderException.java    # runtime → 500
│   ├── TemplateContext.java            # wraps MatchRequest + urlParams (helpers read this)
│   ├── MockboardHandlebars.java        # single configured Handlebars instance
│   └── helper/
│       ├── RequestHelpers.java         # method, path, queryParam, header, body, urlParam
│       ├── TimeHelpers.java            # now, date, uuid
│       └── FakerHelper.java            # faker whitelist → Datafaker
├── engine/matching/
│   ├── PathMatcher.java                # + extractUrlParams(...)
│   └── MatchResult.java                # + bodyMode, urlParams (or parallel field)
├── dispatch/MockDispatchFilter.java    # render hook before writeResponse
├── admin/
│   ├── BranchConfigValidator.java      # + template compile per branch
│   └── MockEndpointService.java        # pass endpoint id to cache invalidate on rebuild
└── domain/MockConfig.java              # ResponseBranch + bodyMode enum

mock-board-ui/src/
├── components/
│   ├── EndpointDrawer.tsx              # Segmented, Monaco lazy, cheat-sheet, 模板 Tag
│   └── TemplateBodyEditor.tsx          # lazy @monaco-editor/react wrapper (new)
├── api/endpoints.ts                    # ResponseBranch.bodyMode type
└── e2e/templates.spec.ts               # D-46..D-48 journeys (new)
```

### Pattern 1: Helpers-only empty root context (D-09, D-08)

**What:** Compile templates with `handlebars.compileInline(source)` and render with an **empty Map** (or sentinel `Object`) as root context. All data access goes through registered helpers that close over `TemplateContext`.

**When to use:** Every template branch render.

**Why:** Prevents `{{request.body}}` or `{{this}}` object graph exposure; matches Mockoon's helper-centric model.

**Example:**

```java
// Source: http://jknack.github.io/handlebars.java/helpers.html
Handlebars handlebars = new Handlebars();
handlebars.registerHelper("queryParam", (context, options) -> {
    String name = options.param(0, "");
    return ctx.queryParamFirst(name); // empty string if missing (D-21)
});
Template template = handlebars.compileInline("{\"id\":\"{{queryParam 'id'}}\"}");
String out = template.apply(Collections.emptyMap());
```

### Pattern 2: Save-time compile, dispatch-time cached apply (D-35, D-36, D-38)

**What:**

1. **Save:** `templateRenderService.compileOrThrow(branchId, body)` — syntax errors → `IllegalArgumentException` with branch id for ProblemDetail.
2. **Cache key:** `endpointId + ":" + branchId + ":" + sha256(body) + ":" + version`
3. **Dispatch:** lookup compiled `Template`, `apply` with timeout wrapper.

**When to use:** All `bodyMode=template` branches.

**Why:** Fails fast in admin plane; avoids per-request compile (Performance trap in PITFALLS.md §Re-compile every request).

### Pattern 3: Path variable capture at Stage 1 (D-11, D-12)

**What:** When `PathType.PARAM` and `PathPattern` matches, call `matchAndExtract` once and attach `Map<String,String>` to the match result.

```java
// Source: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/util/pattern/PathPattern.html
PathPattern.PathMatchInfo info = pathPattern.matchAndExtract(PathContainer.parsePath(normalizedPath));
Map<String, String> vars = info.getUriVariables(); // URL-decode values (D-11)
```

**When to use:** Endpoint path types `PARAM` only; return empty map for EXACT/WILDCARD/REGEX (D-12).

**Why:** `urlParam` must reflect **this match's** captures, not a second parse that could diverge.

### Pattern 4: Mock-plane vs admin-plane errors (D-34, D-35)

| Plane | Failure | HTTP | Body |
|-------|---------|------|------|
| Admin save | Compile/syntax | 400 | ProblemDetail + `branchId` in detail/properties |
| Mock dispatch | Render/timeout/faker | 500 | `{"error":"template render failed","message":"..."}` |
| Mock dispatch | Static body | * | Unchanged Phase 4 behavior |

### Pattern 5: Frontend form field naming (critical integration)

**What:** Phase 4 `EndpointDrawer` form already uses local field name `bodyMode` for **body matching rule type** (`JSON_PATH`, `CONTAINS`, …) mapped to `bodyRule.type`. Phase 5 adds API field `responses[].bodyMode` for **response body static/template**.

**Recommendation:** Keep matching UI as `bodyRuleMode` (form-only) or continue deriving from `bodyRule`; add distinct form field `responseBodyMode` bound to API `responses[n].bodyMode`. **Do not overload** the same form key for two concepts.

[VERIFIED: `EndpointDrawer.tsx` lines 69–74, 173–174 vs CONTEXT D-02]

### Anti-Patterns to Avoid

- **Auto-detect template by `{{` in static body:** Violates D-01/D-27; breaks JSON with literal braces.
- **Render templates in admin preview:** Deferred (D-04); avoid scope creep.
- **Expose root `request` object to Handlebars:** Violates D-09; increases injection surface.
- **Enable `#each` / partials / `helperMissing` passthrough:** Violates D-45; block helpers enable template logic injection.
- **Re-read request body for templates:** Body stream already consumed by `RequestBodyReader` — reuse `MatchRequest.bodySnapshot()` (Pitfall 7).
- **Skip cache invalidation on rebuild:** Stale compiled templates after edit (Pitfall 5).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Template parse/compile | Regex over `{{...}}` | Handlebars.java `compileInline` | Nesting, escaping, triple-stash, error locations |
| JSONPath body extraction | Jackson tree walk ad hoc | Jayway JsonPath (existing) | Consistent with matchers; Jackson 3 provider already configured |
| Fake data generation | Random string utilities | Datafaker with locale + whitelist | Maintained locale data; D-23 provider gate |
| Path `{id}` extraction | Custom regex split | Spring `PathPattern.matchAndExtract` | Same semantics as existing `PathPatternClassifier` |
| Monaco bundling | Embed CodeMirror alternate | `@monaco-editor/react` lazy import | Project stack decision; D-31 bundle control |
| Template compile cache | Unbounded HashMap forever | Caffeine or version-keyed CHM + rebuild invalidation | Memory leak + stale template Pitfall 5 |

**Key insight:** The phase adds **orchestration** (context + cache + UI mode switch) around mature libraries — not a new template language.

## Common Pitfalls

### Pitfall 1: Stale compiled template after save (Pitfall 5)

**What goes wrong:** User edits template; mock plane still returns old rendered output.

**Why it happens:** Cache keyed only by body hash without `MockEndpoint.@Version`; rebuild doesn't invalidate.

**How to avoid:** Include `endpoint.getVersion()` in cache key (D-36); on `RouteRegistry.rebuild()`, call `templateRenderService.invalidateForEndpoints(changedIds)` (D-37).

**Warning signs:** "I saved but mock still shows old faker/name"; cache hit metrics never drop after PUT.

### Pitfall 2: Frontend `bodyMode` name collision

**What goes wrong:** Toggling response template mode overwrites body **matching** mode in form state.

**Why it happens:** Phase 4 reused `bodyMode` for `BodyMatchType` UI field.

**How to avoid:** Separate form keys (`responseBodyMode` vs matching `bodyRule` fields); explicit mapping in `buildBranchPayload` / `branchToForm`.

**Warning signs:** Saving template branch clears JSONPath matcher; wrong `bodyRule` in API payload.

### Pitfall 3: Handlebars HTML escaping breaks JSON

**What goes wrong:** `{{body '$.name'}}` wraps strings in `&quot;` or escapes quotes → invalid JSON.

**Why it happens:** Handlebars escapes `& < > " '` by default [CITED: jknack.github.io/handlebars.java/helpers.html].

**How to avoid:** Document `{{{body '$.x'}}}` for raw insertion (D-17); helper may return `new Handlebars.SafeString(value)` when value is already JSON-safe fragment.

**Warning signs:** E2E JSON parse failures; extra `&quot;` in response bodies.

### Pitfall 4: Built-in block helpers bypass security intent (D-45)

**What goes wrong:** Users use `{{#if}}` / `{{#each}}` to embed unbounded logic.

**Why it happens:** Handlebars.java registers default block helpers.

**How to avoid:** Use a **restricted Handlebars configuration**: register only the Mockboard helper set; override/disallow `partial` and document forbidden helpers in cheat-sheet; reject templates containing `{{#` at compile time if needed (belt-and-suspenders).

**Warning signs:** Templates with conditionals not in helper whitelist still compile.

### Pitfall 5: urlParam on regex/wildcard paths

**What goes wrong:** Users expect `{{urlParam 'id'}}` on regex paths.

**Why it happens:** Only `PathType.PARAM` patterns produce named captures (D-12).

**How to avoid:** `urlParam` helper returns `""` when map lacks key; document in cheat-sheet (D-18).

### Pitfall 6: Body helper on oversized / multipart body

**What goes wrong:** OOM or inconsistent helper output.

**Why it happens:** `RequestBodyReader` returns `null` snapshot when over limit or multipart (D-20).

**How to avoid:** Treat null/oversize `BodySnapshot` like missing — helpers return `""` (D-21); reuse same `maxBytes` config property.

### Pitfall 7: Render timeout on virtual thread

**What goes wrong:** Slow template blocks carrier under load.

**Why it happens:** CPU-heavy Handlebars on request thread (related to Pitfall 4 in PITFALLS.md for delays).

**How to avoid:** Run render on small **platform-thread** executor with `Future.get(1, SECONDS)` (D-39 discretion); cancel/interrupt on timeout.

## Code Examples

### Save-time compile validation

```java
// Source: http://jknack.github.io/handlebars.java/helpers.html
public void validateCompile(String branchId, String templateSource) {
    try {
        handlebars.compileInline(templateSource);
    } catch (HandlebarsException ex) {
        throw new IllegalArgumentException(
            "Template compile failed for branch " + branchId + ": " + ex.getMessage());
    }
}
```

### Dispatch-time render with empty root context

```java
Template compiled = cache.get(cacheKey, () -> handlebars.compileInline(templateSource));
String rendered = compiled.apply(Collections.emptyMap());
```

### urlParam extraction (PARAM paths only)

```java
// Source: Spring PathPattern Javadoc
public static Map<String, String> extractNamedParams(PathType type, Object compiled, String path) {
    if (type != PathType.PARAM || !(compiled instanceof PathPattern pattern)) {
        return Map.of();
    }
    PathPattern.PathMatchInfo info = pattern.matchAndExtract(PathContainer.parsePath(path));
    if (info == null) return Map.of();
    Map<String, String> decoded = new HashMap<>();
    info.getUriVariables().forEach((k, v) ->
        decoded.put(k, UriUtils.decode(v, StandardCharsets.UTF_8)));
    return Map.copyOf(decoded);
}
```

### Datafaker zh_CN + dot path

```java
// Source: https://www.datafaker.net/documentation/getting-started/
private static final Faker FAKER = new Faker(new Locale("zh", "CN"));

// {{faker 'name.fullName'}} → FAKER.name().fullName()
```

### Lazy Monaco in React (D-31)

```tsx
// Source: @monaco-editor/react README pattern [ASSUMED: standard usage]
const MonacoEditor = lazy(() => import('@monaco-editor/react'))

{responseBodyMode === 'template' ? (
  <Suspense fallback={<Spin />}>
    <MonacoEditor height="240px" language="handlebars" theme="vs" value={body} onChange={...} />
  </Suspense>
) : (
  <Input.TextArea rows={6} ... />
)}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `${request.xxx}` in PROJECT.md narrative | Mockoon `{{helper}}` syntax | Phase 5 CONTEXT lock | UI cheat-sheet and tests use Handlebars helpers |
| Plain TextArea for all bodies | Segmented static/template + Monaco | Phase 5 | Bundle size controlled via lazy import |
| Path match without capture | `matchAndExtract` for `{param}` | Phase 5 | Enables `urlParam` without regex capture (deferred) |
| Static-only `IndexedBranch.body` | body + `bodyMode` + render hook | Phase 5 | `MatchResult` carries mode; filter renders conditionally |

**Deprecated/outdated:**

- **JavaFaker:** use Datafaker (STACK.md)
- **Nashorn / JSR-223 for templates:** Phase 5 is Handlebars only; GraalJS deferred to DYN-03/04

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Handlebars.java **4.5.1** resolves on Maven Central | Standard Stack | Build failure — fall back to 4.4.0 or verify release lag |
| A2 | Datafaker **2.5.4** resolves on Maven Central | Standard Stack | Pin 2.4.3 if 2.5.4 unavailable; re-test zh_CN providers |
| A3 | Monaco built-in `handlebars` language id works in monaco-editor peer | Standard Stack | Use `html` + snippets fallback (discretion D-29) |
| A4 | Handlebars.java can restrict block helpers without forking | Common Pitfalls | Add compile-time `{{#` rejection |
| A5 | `Future.get(1s)` on platform pool reliably bounds template render | Architecture | May need `ExecutorService` dedicated pool sizing in load tests |

**If this table is empty:** N/A — five assumptions require planner awareness.

## Open Questions

**Status: RESOLVED (2026-06-29 revision)**

1. **Caffeine vs ConcurrentHashMap for D-36** — **RESOLVED: Caffeine**
   - Decision: Add `com.github.ben-manes.caffeine:caffeine` to `pom.xml`; `TemplateRenderService` uses Caffeine cache with key `endpointId:branchId:sha256(body):version` and `invalidateForEndpoints` on rebuild (D-37).
   - Rationale: Bounded eviction + cleaner per-key invalidation vs raw CHM; approved in Package Legitimacy Audit.

2. **Handlebars built-in `if`/`each` availability** — **RESOLVED: compile-time reject `{{#` / `{{>`**
   - Decision: `MockboardHandlebars` / `TemplateRenderService.validateCompile` rejects templates containing `{{#` or `{{>` before `compileInline` (D-45 belt-and-suspenders). Add regression test in `TemplateRenderServiceTest` and `MockEndpointApiTest` for `{{#if}}` blocked at save.
   - Rationale: Handlebars.java builtins cannot be fully disabled without forking; compile-time scan matches RESEARCH Pitfall 4 mitigation.

3. **ProblemDetail shape for branch template errors (D-35)** — **RESOLVED: `ProblemDetail.setProperty("branchId", uuid)`**
   - Decision: `validateCompile` throws `IllegalArgumentException` with parseable `branchId=<uuid>` prefix; `GlobalExceptionHandler.handleIllegalArgument` parses UUID and calls `detail.setProperty("branchId", branchId)` — same pattern as existing `setProperty("code", "VERSION_CONFLICT")` for optimistic lock. Human-readable detail: 分支模板语法错误. UI reads `properties.branchId` to select branch index.
   - Rationale: Matches existing `GlobalExceptionHandler` RFC 7807 property convention; avoids ad-hoc detail-only encoding.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Backend build/test | ⚠️ | `java` on PATH reports 1.8; project uses toolchain 21 | Maven `toolchains.xml` selects JDK 21 (existing `pom.xml` plugin) [VERIFIED: pom.xml] |
| Node.js 20.19+ / 22.12+ | Frontend/Vite | ✓ | v24.5.0 | — |
| npm | Frontend deps | ✓ | (bundled) | — |
| Docker/Podman | `*IT.java` Testcontainers | ✓ assumed | — | ITs may skip if unavailable; unit tests still run |
| Maven | Backend | ✓ | 3.9+ assumed | — |

**Missing dependencies with no fallback:**

- None blocking Phase 5 implementation if JDK 21 toolchain already configured for prior phases.

**Missing dependencies with fallback:**

- JDK 8 on PATH only — use Maven toolchain (existing project pattern).

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 (Spring Boot 4.1 starter-test); Vitest 4.x + RTL; Playwright 1.61 |
| Config file | `pom.xml` surefire/failsafe; `mock-board-ui/vite.config.ts` (vitest); `mock-board-ui/playwright.config.ts` |
| Quick run command | `mvn test` + `cd mock-board-ui && npm test` |
| Full suite command | `mvn verify` + `cd mock-board-ui && npm run test:e2e` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DYN-01 | `{{queryParam}}`, `{{header}}`, `{{body '$.x'}}`, `{{urlParam}}`, `{{path}}`, `{{method}}` | unit (parameterized) | `mvn test -Dtest=Template*HelperTest` | ❌ Wave 0 |
| DYN-01 | Template echo on mock plane | integration | `mvn verify -Dit.test=BranchDispatchIT#template*` | ❌ Wave 0 (extend existing IT) |
| DYN-02 | `{{now}}`, `{{date}}`, `{{uuid}}`, `{{faker '...'}}` whitelist | unit (parameterized) | `mvn test -Dtest=FakerHelperTest,TimeHelpersTest` | ❌ Wave 0 |
| DYN-02 | Faker field present in HTTP response | e2e | `cd mock-board-ui && npx playwright test e2e/templates.spec.ts -g faker` | ❌ Wave 0 |
| D-35 | Invalid template blocked on save | unit + e2e | `mvn test -Dtest=TemplateRenderServiceTest` + Playwright `invalid template` | ❌ Wave 0 |
| D-27 | Static branch ignores `{{` | unit + e2e | `BranchDispatchIT#staticBodyWithMustacheLiteral` + Playwright static regression | ❌ Wave 0 |
| D-46–48 | Four core journeys + UI Monaco + static regression | e2e | `npm run test:e2e -- e2e/templates.spec.ts` | ❌ Wave 0 |
| D-47 | Segmented + Monaco mount | component | `npm test -- EndpointDrawer.test.tsx` | ✅ extend existing |
| D-49 | Helper matrix coverage | unit | per-helper `*Test.java` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `mvn test -Dtest=<focused>Test` and `cd mock-board-ui && npm test -- <Component>.test.tsx`
- **Per wave merge:** `mvn test` + `mock-board-ui/npm test`
- **Phase gate:** `mvn verify` + `npm run test:e2e` green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] `src/main/java/com/mockboard/engine/template/` package + `TemplateRenderService`
- [ ] `src/test/java/com/mockboard/engine/template/*HelperTest.java` — parameterized per D-49
- [ ] `src/test/java/com/mockboard/engine/template/TemplateRenderServiceTest.java` — compile/timeout/cache
- [ ] Extend `BranchDispatchIT.java` — template query echo, urlParam, live reload
- [ ] `mock-board-ui/src/components/TemplateBodyEditor.tsx` + Vitest mount test
- [ ] `mock-board-ui/e2e/templates.spec.ts` — D-46..D-48
- [ ] `mock-board-ui/src/api/endpoints.ts` — `bodyMode?: 'static' | 'template'` on `ResponseBranch`
- [ ] `pom.xml` dependencies: handlebars, datafaker
- [ ] `mock-board-ui/package.json` dependency: `@monaco-editor/react`

## Security Domain

### Applicable ASVS Categories (Level 1)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | no | N/A — admin auth deferred |
| V3 Session Management | no | N/A |
| V4 Access Control | no | N/A v1 |
| V5 Input Validation | **yes** | Save-time template compile; `@Size(max=1_048_576)` on body; faker provider whitelist; 1s render timeout |
| V6 Cryptography | no | UUID v4 only for mock data |
| V10 Malicious Code | **yes** | No partials/blocks; helpers-only context; no outbound URL fetch in templates (PITFALLS SSRF row) |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Template logic injection via block helpers / partials | Tampering / Elevation | D-45: custom helpers only; compile-time reject `{{#` / `{{>`; no `helperMissing` passthrough [CITED: PITFALLS.md Security] |
| Unbounded template CPU (DoS) | Denial of Service | D-39: 1s render timeout on platform executor; body size cap D-20/D-44 |
| SSRF via template fetching URLs | Spoofing | Out of scope — do not add URL-fetch helpers (deferred `{{url}}`) |
| Error stack disclosure on mock plane | Information disclosure | D-34: generic JSON message; log stack server-side only |

## Sources

### Primary (HIGH confidence)

- Codebase: `MockConfig.java`, `MockDispatchFilter.java`, `MatchRequest.java`, `RouteRegistry.java`, `PathMatcher.java`, `EndpointDrawer.tsx`, `BranchDispatchIT.java` [VERIFIED: grep/read]
- Handlebars.java helpers — http://jknack.github.io/handlebars.java/helpers.html
- Spring `PathPattern.matchAndExtract` — https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/util/pattern/PathPattern.html
- Datafaker getting started — https://www.datafaker.net/documentation/getting-started/
- Mockoon templating overview — https://mockoon.com/docs/latest/templating/overview/
- `.planning/research/PITFALLS.md` Pitfall 5 (cache), Security (template injection)

### Secondary (MEDIUM confidence)

- `.planning/research/STACK.md` — Handlebars 4.5.1, Datafaker 2.5.4 pins
- `.planning/research/ARCHITECTURE.md` — Response pipeline STATIC | TEMPLATE | SCRIPT
- GitHub jknack/handlebars.java README — TemplateCache interface
- npm `@monaco-editor/react@4.7.0`

### Tertiary (LOW confidence — verify at implementation)

- Maven Central search index `latestVersion` for handlebars 4.4.0 / datafaker 2.4.3 (may lag pinned versions)

## Metadata

**Confidence breakdown:**

- Standard stack: **MEDIUM** — libraries are correct choices and locked; exact Maven patch versions need resolve check (A1/A2)
- Architecture: **HIGH** — clear insertion points in verified Phase 4 code
- Pitfalls: **HIGH** — naming collision and cache invalidation are concrete; Handlebars builtin restriction needs spike (A4)

**Research date:** 2026-06-29
**Valid until:** 2026-07-29 (30 days — stable libraries; verify Maven coordinates on plan day)
