# Phase 3: 多维匹配引擎与优先级 - Research

**Researched:** 2026-06-23
**Domain:** Self-built multidimensional HTTP mock matching engine (method/path/query/header/body + priority/specificity) on Spring Boot 4.1 immutable snapshot + React/AntD matching-rules editor
**Confidence:** HIGH (snapshot reload, dual-plane dispatch, and Phase-2 spine are codebase-verified; path scoring and JsonPath/Jackson-3 integration are grounded in Spring/WireMock docs and Jayway 3.0.0 release notes; regex ReDoS mitigation is MEDIUM)

<user_constraints>
## User Constraints (from CONTEXT.md)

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

### Deferred Ideas (OUT OF SCOPE)
- **路径变量捕获进响应模板** — Phase 5（DYN-01）
- **多响应分支与每分支独立匹配** — Phase 4（RESP-01）
- **响应状态码 / header 配置** — Phase 4（RESP-02/03）
- **UI「试匹配 / 为什么命中」dry-run** — Phase 7（LOG-02）；引擎可预埋胜者记录
- **multipart body 匹配** — v1.x 或更后
- **高级 JSON 直编 MockConfig** — 非 Phase 3
- **多实例配置同步（LISTEN-NOTIFY / version poll）** — 延续 Phase 2 延期，超出 LIVE-02 单节点快照范围
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| MATCH-01 | 支持按 HTTP method 匹配 | `IndexedRoute` carries `method` + `ANY`; sort key layer 1 (`methodScore` 0=exact, 1=ANY); extend DTO validation to allow `ANY` |
| MATCH-02 | 支持按 path 匹配（精确、路径参数、正则） | `PathPatternParser` for exact/`{param}`/`*`/`**` + compiled `Pattern` for full-path regex (D-01/D-02); extended `PathNormalizer` with URL-decode + `//` collapse (D-05); §Path Specificity Scoring Table |
| MATCH-03 | 支持按 query 参数匹配 | `MockConfig.queryRules[]` with exact/regex/present/absent; multi-value OR per name (D-23); case-sensitive values [ASSUMED default] |
| MATCH-04 | 支持按 header 匹配 | `MockConfig.headerRules[]`; header **name** case-insensitive (D-19) |
| MATCH-05 | 支持按 body 匹配（JSON 语义 / JSONPath、包含、正则） | Jackson 3 `JsonNode` semantic equal/subset; Jayway JsonPath 3.0.0 + `Jackson3JsonProvider`; bounded body buffer + gzip decode (D-24/D-25); §Body Pipeline |
| MATCH-06 | 支持显式优先级与确定性命中排序 | Four-key sort: `methodScore` → `pathSpecificity` → `priority` → `id` (D-04/D-12/D-15); unit matrix in §Path Specificity Scoring Table |
| MATCH-07 | 无匹配时返回可配置的默认/兜底响应 | Catchall `ANY /**` mock in normal match order (D-27) → global settings row (new API) → Phase 2 fixed 404 JSON (D-28) |
| LIVE-02 | 配置变更在并发请求下安全切换 | Keep `AtomicReference<RoutingTable>` immutable swap; compile regex/PathPattern at rebuild; concurrency IT under read load (Pitfall 5) |
</phase_requirements>

## Summary

Phase 3 thickens the Phase-2 routing spine from **exact `Map<method+path, Route>`** into a **deterministic multidimensional matcher** while preserving the same read path: `routingRef.get().match(requestContext)` with no locks. The engine must classify WireMock-style single-field paths (exact / `{param}` / Ant `*`·`**` / full-path regex), normalize inbound paths (leading slash, no trailing slash, **URL-decode**, **collapse `//`**, case-sensitive), filter candidates by HTTP method (concrete beats `ANY`), apply optional query/header/body AND-rules, then pick exactly one winner by **path specificity → priority → UUID lex order**. Unmatched traffic falls through **catchall mock → global fallback settings → fixed 404 JSON** (D-27/D-28).

The highest-risk new work is **body matching under real HTTP semantics** (charset, `Content-Encoding`, size caps, single-pass read) — Pitfall 7. Research recommends a **`RequestBodySnapshot`** built once per mock-plane request: decode gzip/deflate up to `mock.matching.request-body-max-bytes` (default **1 MiB**, aligned with existing `MockConfig.body` `@Size(max=1_048_576)`), then feed matchers. JSON semantic modes use **Jackson 3 `JsonNode`** (not string equality); JSONPath uses **Jayway 3.0.0** with **`Jackson3JsonProvider`** configured once at startup. `multipart/form-data` with configured body rules **fails the body dimension** (consistent non-match).

Schema change is minimal: **Flyway `V2__drop_method_path_unique.sql`** drops `idx_mock_endpoint_method_path`; matching rules live in **`MockConfig`** JSON (`queryRules`, `headerRules`, `bodyRule`) per D-01/D-02 forward-compat. Admin UI upgrades from Modal to **wide Drawer + Tabs** (Path / Query / Header / Body) with `Form.List` dynamic rows.

**Primary recommendation:** Add `com.jayway.jsonpath:json-path:3.0.0`; introduce `engine/matching/` (`PathPatternClassifier`, `PathMatcher`, `QueryMatcher`, `HeaderMatcher`, `BodyMatcher`, `MatchScorer`, `MatchResult`); replace `RoutingTable.match(method,path)` with `match(MatchRequest)` returning `Optional<MatchResult>`; extend `RouteRegistry.rebuild()` to compile patterns and load global fallback; extend `MockDispatchFilter` to build `MatchRequest`, apply fallback chain, stash `winnerEndpointId` on request attribute for Phase 7; Flyway V2 drop unique index; UI `CreateEndpointDrawer` with Tabs + duplicate-path confirm.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Path pattern classify + validate on save | API / Backend | Browser (form hints) | Bean Validation + `PathPatternClassifier` at service boundary; UI shows inline examples (D-09) |
| Multidimensional match + scoring | API / Backend (engine) | — | Framework-agnostic `engine/matching/*`; unit-testable without Spring |
| Immutable snapshot publish (LIVE-02) | API / Backend | — | `RouteRegistry` + `AtomicReference`; compile artifacts at rebuild |
| Request body buffer/decode | API / Backend (dispatch) | — | `MockDispatchFilter` / `RequestBodyReader` on mock plane only |
| Global fallback settings CRUD | API / Backend → Database | Browser | New `GlobalSettings` entity/API; folded into snapshot or sidecar ref |
| Matching rules editor UI | Browser / Client | API / Backend | AntD Drawer/Tabs/Form.List; POST payload maps to `MockConfig` |
| Duplicate method+path warning | Browser / Client | API (optional hint) | Confirm modal (D-16); API may return non-blocking warning field |
| Path type + priority list columns | Browser / Client | — | Client renders tags from `pathType` enum returned by API |

## Standard Stack

### Core (backend — new dependency)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Jayway JsonPath (`com.jayway.jsonpath:json-path`) | **3.0.0** | Body JSONPath conditions (MATCH-05) | Java 17+ baseline; ships **Jackson 3** providers (`Jackson3JsonProvider`, `Jackson3MappingProvider`) — required for Boot 4 / `tools.jackson.*` default. `[CITED: github.com/json-path/JsonPath json-path-3.0.0]` |
| Spring Framework `PathPattern` / `PathPatternParser` | BOM (Spring 7.0) | Parse/match exact, `{var}`, `*`, `**` path patterns | Already on classpath via `spring-web`; case-sensitive parser matches D-06. **Do not** reuse `PathPattern.SPECIFICITY_COMPARATOR` as mock semantics — CONTEXT D-04 ordering differs. `[CITED: docs.spring.io PathPattern]` |
| Jackson 3 (`tools.jackson.databind`) | BOM (Boot 4.1) | JSON semantic tree compare, JsonPath provider alignment | Already used in `MockDispatchFilter`; extend for body matchers |
| JDK `java.util.regex.Pattern` | 21 | Full-path regex patterns (D-02), query/header/body regex rules | Compile at snapshot rebuild; validate syntax on save |

**No other new backend dependencies required.** Gzip inflate uses `java.util.zip.GZIPInputStream`; charset via `Charset.forName` with UTF-8 default.

### Core (frontend — no new packages)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Ant Design (`antd`) | 6.4.5 (installed) | `Drawer`, `Tabs`, `Form.List`, `Select`, `Input`, `Tag` | Locked D-29/D-30; Drawer+Tabs pattern is standard AntD admin UX `[CITED: ant.design]` |
| native `fetch` | built-in | Settings + endpoint CRUD | Phase 2 pattern; extend for global fallback API |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Spring `ContentCachingRequestWrapper` | servlet API | Optional reference for bounded buffering | Prefer custom `BoundedBodyReader` with explicit max bytes — wrapper still needs size cap (Pitfall 7) |
| `org.springframework.util.AntPathMatcher` | Spring (deprecated for MVC) | — | **Do not use** for mock semantics; use `PathPattern` + custom regex |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Jayway JsonPath 3.0.0 | JsonPath read via Jackson `JsonNode` + manual pointer | Reinvents JSONPath; Jayway is STACK.md locked choice |
| Custom path scoring | Spring `PathPattern.SPECIFICITY_COMPARATOR` wholesale | Spring weights `{var}`=1, `*`=100 — **does not match** D-04 ordering (wildcard before `{param}`) |
| Second `AtomicReference` for global fallback | Fold fallback into `RoutingTable` | Single snapshot object is simpler for LIVE-02 — include `FallbackConfig` inside `RoutingTable` |
| Modal (Phase 2) | Drawer (Phase 3) | Drawer required by D-29 for tabbed matching editor |

**Installation:**
```bash
# pom.xml — explicit version (not in Spring BOM)
#   com.jayway.jsonpath:json-path:3.0.0
```

**Version verification:** JsonPath **3.0.0** published 2026-02-22; requires `tools.jackson.core:jackson-databind:3.0.3+` on classpath (satisfied by Boot 4.1 BOM). `[CITED: github.com/json-path/JsonPath releases/tag/json-path-3.0.0]`

## Package Legitimacy Audit

> Backend primary ecosystem is **Maven Central**. `gsd-tools query package-legitimacy check` covers npm/pypi/crates only — Jayway vetted via official GitHub release + Maven coordinates in STACK.md.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| `com.jayway.jsonpath:json-path` | Maven Central | 10+ yrs (3.0.0 Feb 2026) | widely used | github.com/json-path/JsonPath | OK | Approved — STACK.md locked |
| `antd` / `@ant-design/icons` | npm | current 6.4.5 | ~3M/wk | github.com/ant-design/ant-design | OK | Already installed Phase 2 |

**Packages removed due to [SLOP]:** none.

## Architecture Patterns

### System Architecture Diagram

```
[HTTP request @ mock.port]
        │
        ▼
┌───────────────────────────────────────────────────────────────────┐
│ MockDispatchFilter                                                 │
│  1. path = PathNormalizer.normalizeDecode(requestURI)  (D-05)   │
│  2. bodySnapshot = RequestBodyReader.read(request) [bounded]      │
│  3. MatchRequest = {method, path, query, headers, bodySnapshot}   │
└───────────────────────────────┬───────────────────────────────────┘
                                ▼
┌───────────────────────────────────────────────────────────────────┐
│ RoutingTable.match(MatchRequest)  ← routingRef.get()  (lock-free) │
│  A. enabled routes only (D-17)                                    │
│  B. pathMatcher.matches(route, path)                              │
│  C. method compatible (route.method == req.method OR ANY)         │
│  D. AND queryRules / headerRules / bodyRule (skip empty dims)     │
│  E. sort winners: methodScore ↑ pathSpec ↑ priority ↑ id          │
│  F. return MatchResult(endpointId, route) or empty                │
└───────────────────────────────┬───────────────────────────────────┘
                                │ miss
                                ▼
              catchall ANY /** in table? → global fallback config?
                                │ still miss
                                ▼
              Phase 2 fixed 404 JSON {error,method,path}  (D-28)

[Admin save endpoint / settings]
        → JPA persist → RouteRegistry.rebuild() → new RoutingTable → ref.set()
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── engine/
│   ├── routing/
│   │   ├── RoutingTable.java      # match(MatchRequest) → Optional<MatchResult>
│   │   ├── Route.java             # + endpointId, method, path, pathType, priority, rules…
│   │   ├── RouteRegistry.java     # rebuild: compile PathPattern/Pattern, load fallback
│   │   └── PathNormalizer.java    # + percentDecode, collapseDuplicateSlashes
│   └── matching/
│       ├── PathPatternClassifier.java
│       ├── PathMatcher.java
│       ├── QueryMatcher.java
│       ├── HeaderMatcher.java
│       ├── BodyMatcher.java
│       ├── MatchRequest.java
│       ├── MatchResult.java
│       └── MatchScorer.java
├── dispatch/
│   ├── MockDispatchFilter.java    # build MatchRequest, fallback chain
│   └── RequestBodyReader.java
├── admin/
│   ├── GlobalSettingsController.java
│   ├── GlobalSettingsService.java
│   └── dto/…                      # matching rule DTOs nested in MockConfig
├── domain/
│   ├── MockConfig.java            # + queryRules, headerRules, bodyRule records
│   └── GlobalSettings.java        # fallback status/body/contentType (or JSON row)
src/main/resources/db/migration/
└── V2__drop_method_path_unique.sql
mock-board-ui/src/components/
├── CreateEndpointDrawer.tsx       # replaces Modal; Tabs + Form.List
├── EndpointTable.tsx              # + priority, path type Tag
└── GlobalFallbackSettings.tsx     # new settings page/section
```

### Path Specificity Scoring Table (D-04 — unit-test matrix)

**Goal:** Lower `pathSpecificityScore` = more specific. Tie-break after method layer: `pathSpecificity` → `priority` (1–99, lower wins) → `UUID` string compare.

#### Per-segment weights (non-regex patterns)

| Segment kind | Weight | Example segment |
|--------------|--------|-----------------|
| Exact literal | **0** | `users`, `me`, `v1` |
| Single-segment wildcard `*` | **10** | `*` in `/api/*/items` |
| Path parameter `{name}` | **20** | `{id}` in `/users/{id}` |
| Multi-segment `**` | **50** | `**` in `/api/**` |

**Total path score** = sum of segment weights + **length bonus** `max(0, 200 - normalizedPatternLength)` so longer literal prefixes beat shorter wildcards at same weight class (WireMock "more specific path wins" intuition). `[ASSUMED]` length bonus constants — planner may tune; tests lock relative ordering.

#### Full-path regex (D-02)

| Kind | Score formula |
|------|----------------|
| Regex path | **1000** + `pattern.length()` |

Regex always loses to any non-regex pattern with the same matching candidates unless priority overrides.

#### Method layer (D-12)

| Stub method | `methodScore` (when request method = M) |
|-------------|----------------------------------------|
| Exact `M` | **0** |
| `ANY` | **1** |

#### Documented ordering examples (must hold in `MatchScorerTest`)

| Request | Candidates (all match path+method) | Winner | Why |
|---------|-----------------------------------|--------|-----|
| `GET /users/me` | A: exact `/users/me` pri 5; B: `/users/{id}` pri 1 | **A** | pathSpec 0 < 20 despite lower priority |
| `GET /users/42` | A: `/users/{id}` pri 5; B: `/users/*` pri 1 | **A** | `{param}` 20 < `*` 10? **Wait** — `*` is 10, `{param}` is 20, so `*` is MORE specific. Winner: **B** (`/users/*`) |
| `GET /a/b/c` | A: `/a/**` ; B: `/a/*/c` | **B** | `*` segment 10 + literals < `**` 50 |
| `GET /x` | A: `GET` exact; B: `ANY` same pathSpec | **A** | methodScore 0 < 1 |
| Same pathSpec + priority | A pri 3 id `…b`; B pri 3 id `…a` | **B** | UUID lex |
| Catchall | `ANY /**` pri 99 vs global settings | **mock** | D-27 — catchall participates in normal match sort |

> **Correction check for `/users/42`:** per D-04, single-segment `*` (10) beats `{param}` (20). Unit tests must encode this ordering.

#### Path type auto-detection (save-time, D-01)

```
1. If unclosed `{` / invalid PathPattern parse → 400 validation error
2. If classified REGEX (see below) → compile Pattern("^" + regexBody + "$"); invalid → 400
3. Else parse with PathPatternParser(caseSensitive=true) → EXACT | PARAM | WILDCARD

REGEX detection heuristic (conservative):
  - Pattern starts with `/` AND contains any of: `\d` `\w` `[` `(` `+` `?` `{` `|` `^` `$`
  - AND is NOT solely a PathPattern (no unescaped `{param}` / `*` tokens without regex metachars)
Planner may refine; invalid regex caught at compile time.
```

### Pattern 1: Immutable Snapshot with Compiled Matchers (LIVE-02, D-34)

**What:** `RouteRegistry.rebuild()` loads enabled endpoints, classifies paths, compiles `PathPattern` or `Pattern`, parses query/header/body rules into immutable matcher objects, bundles global fallback + catchall metadata into a new `RoutingTable`, then `routingRef.set(table)`.

**When to use:** Every admin write (endpoint create/update, settings save).

**Why:** Regex/PathPattern compilation is not free — do it off the hot path. Readers never observe half-compiled state (Pitfall 5).

```java
// read path — unchanged from Phase 2
MatchResult hit = routingRef.get().match(matchRequest);
```

### Pattern 2: Two-Phase Candidate Selection (D-12)

**What:**
1. **Filter:** path matches AND method compatible AND all configured dimensions match (AND).
2. **Sort** survivors by `(methodScore, pathSpecificity, priority, id)`.

**When to use:** Every mock-plane request.

**Note:** Do **not** use WireMock default "most recently added wins" — MATCH-06 requires deterministic ordering.

### Pattern 3: Body Pipeline (D-24/D-25/D-26, Pitfall 7)

**What:**
1. If no route in the candidate set needs body rules, **skip reading body** (optimization).
2. Else read raw bytes up to `mock.matching.request-body-max-bytes` (default `1048576`).
3. Resolve charset: `Content-Type` parameter `charset`, else UTF-8.
4. If `Content-Encoding: gzip` (or `x-gzip`), inflate with **decompressed byte counter** — abort if exceeds max.
5. Build `String` or keep `byte[]` for binary-safe `contains`/`regex`.

**Matcher behaviors (Claude's discretion resolved):**

| Body rule type | `Content-Type` is JSON | `multipart/form-data` | empty body |
|----------------|------------------------|----------------------|------------|
| JSON semantic equal/subset | compare `JsonNode` | **no match** (D-26) | match if rule expects empty JSON (`{}` / `null`) |
| JSONPath | Jayway `read` | **no match** | path must exist / rule defines empty |
| contains / regex | run on decoded string | **no match** | match empty string if configured |

**On buffer exceed:** treat as **body dimension failure** for routes with body rules; routes without body rules still eligible; log at WARN once per request.

### Pattern 4: Fallback Chain (MATCH-07, D-27/D-28)

**What:**
1. Normal `RoutingTable.match` (includes user-defined `ANY /**` catchalls sorted by priority/specificity).
2. If empty, apply **`GlobalSettings.fallback`** (status + body + contentType) from snapshot.
3. If unset, write Phase 2 **404 JSON** (not ProblemDetail).

**Catchall convention:** Document that `method=ANY`, `path=/**`, high numeric priority (e.g. 99) acts as team-visible default — no special-case code path needed if step 1 is correct.

### Pattern 5: MockConfig JSON Shape (forward-compatible)

```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
    String description,
    @Size(max = 1_048_576) String body,
    @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType,
    List<QueryRule> queryRules,      // nullable / empty = ignore dimension
    List<HeaderRule> headerRules,
    BodyRule bodyRule) { ... }

public record QueryRule(String name, QueryMatchType type, String value) {}
public record HeaderRule(String name, HeaderMatchType type, String value) {}
public record BodyRule(BodyMatchType type, String value, JsonSemanticMode semanticMode) {}
```

Enums: `EXACT`, `REGEX`, `ABSENT` (query/header); body: `JSON_EQUAL`, `JSON_SUBSET`, `JSON_PATH`, `CONTAINS`, `REGEX`.

### Anti-Patterns to Avoid

- **Reusing Spring MVC handler resolution / `AntPatternComparator` for mock winner** — non-deterministic vs admin plane; wrong specificity order (Anti-Pattern 1, Pitfall 6).
- **String-equality JSON body match** — whitespace/key-order false negatives (Pitfall 7).
- **Reading `InputStream` twice** — match then log; buffer once (Phase 7 prep).
- **In-place mutation of route list on save** — use new `RoutingTable` (Phase 2 Pattern 2).
- **Keeping `UNIQUE(method,path)`** — blocks legitimate multi-rule endpoints (D-07).
- **Blocking 409 on duplicate method+path** — D-16 is confirm dialog, not hard reject; remove `DataIntegrityViolationException` → 409 handler for this index once dropped.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSONPath evaluation | Custom pointer walker | Jayway 3.0.0 + `Jackson3JsonProvider` | Filter expressions, providers, Jackson 3 alignment |
| JSON semantic equality | String canonicalization | Jackson 3 `JsonNode.equals` / subset walker | Key order, number types, nested structures |
| Ant-style path parsing | Regex soup | Spring `PathPatternParser` + explicit regex branch | Edge cases (`**` only at end), case sensitivity |
| Gzip decoding | External lib | `GZIPInputStream` + bounded byte counter | JDK built-in |
| Live reload concurrency | `synchronized` route list | `AtomicReference` + immutable table | Proven Phase 2 pattern |
| Priority/specificity sort | HashMap iteration order | Explicit `Comparator` chain + unit matrix | MATCH-06 determinism |

**Key insight:** Phase 3 complexity lives in **matcher correctness and ordering**, not framework plumbing. Reuse Spring/Jayway/Jackson for parsing; own only the **scoring comparator** and **snapshot lifecycle**.

## Common Pitfalls

### Pitfall 6 (continued): Wrong mock wins
**What goes wrong:** `/users/me` loses to `/users/{id}`; reordering endpoints changes behavior.
**How to avoid:** Locked comparator chain + `MatchScorerTest` matrix above; never insertion-order.
**Verification:** Parameterized JUnit tests for §ordering examples; restart-invariant (load order shuffle).

### Pitfall 7: Body charset / gzip / OOM
**What goes wrong:** UTF-8 assumed; gzip body fails; large upload OOMs.
**How to avoid:** Pattern 3 body pipeline; default 1 MiB cap; decode `Content-Encoding`.
**Verification:** IT with `Content-Type: application/json; charset=Shift_JIS`, gzip body, oversize body.

### Pitfall 5: Torn reads on reload
**What goes wrong:** Half-updated rules during concurrent traffic.
**How to avoid:** Immutable snapshot swap only; rebuild synchronously on admin write before HTTP 201.
**Verification:** `LiveReloadConcurrencyIT` — sustained mock GETs while POST saves; no exceptions; winner flips only after save completes.

### Path normalization drift (D-05 extension)
**What goes wrong:** Stored `/users` vs request `/users%2Ffoo` or `//users//x` misses.
**How to avoid:** Extend `PathNormalizer` once: `URLDecoder.decode(path, UTF_8)` then collapse `//` (preserve `http://` not applicable on path-only).
**Verification:** `PathNormalizerTest` cases for `%2F`, `%61`, `//a//b`.

### Regex denial-of-service
**What goes wrong:** User-supplied regex in path/query/header/body stalls dispatch thread.
**How to avoid:** `@Size(max=512)` on regex fields; document ReDoS risk; optional future timeout wrapper.
**Verification:** Save rejects overlong patterns; engine tests use simple patterns.

## Code Examples

### Jayway JsonPath 3.x + Jackson 3 provider (startup config)

```java
// Source: github.com/json-path/JsonPath json-path-3.0.0 README
@Configuration
class JsonPathConfig {
    @PostConstruct
    void configureJsonPath() {
        Configuration.setDefaults(new Configuration.Defaults() {
            private final JsonProvider jsonProvider = new Jackson3JsonProvider();
            private final MappingProvider mappingProvider = new Jackson3MappingProvider();

            @Override public JsonProvider jsonProvider() { return jsonProvider; }
            @Override public MappingProvider mappingProvider() { return mappingProvider; }
            @Override public Set<Option> options() { return EnumSet.noneOf(Option.class); }
        });
    }
}
```

### JSON semantic equal vs subset (MATCH-05, D-21)

```java
// tools.jackson.databind — Boot 4 default
JsonNode expected = objectMapper.readTree(rule.value());
JsonNode actual = objectMapper.readTree(bodyText);

boolean match = switch (rule.semanticMode()) {
    case EQUAL -> expected.equals(actual);           // key order ignored; array order sensitive
    case SUBSET -> JsonSubset.contains(actual, expected); // recursive: expected ⊆ actual
};
```

### PathPattern match (non-regex)

```java
// Source: Spring PathPattern — case-sensitive parser
PathPatternParser parser = new PathPatternParser();
parser.setMatchOptionalTrailingSeparator(false);
PathPattern pattern = parser.parse("/users/{id}");
PathContainer path = PathContainer.parsePath(normalizedRequestPath);
boolean ok = pattern.matches(path);
```

### Flyway V2 — drop unique index (D-07)

```sql
-- V2__drop_method_path_unique.sql
-- Portable: both H2 (MODE=PostgreSQL) and PostgreSQL support DROP INDEX IF EXISTS
DROP INDEX IF EXISTS idx_mock_endpoint_method_path;
```

### Comparator chain (MATCH-06)

```java
Comparator<IndexedRoute> WINNER_ORDER = Comparator
    .comparingInt(IndexedRoute::methodScore)
    .thenComparingInt(IndexedRoute::pathSpecificityScore)
    .thenComparingInt(IndexedRoute::priority)
    .thenComparing(IndexedRoute::id);
```

### AntD Drawer + Tabs skeleton (D-29/D-30)

```tsx
// Source: ant.design Drawer + Tabs + Form.List patterns
<Drawer width={720} open={open} title="新建接口" onClose={onClose}>
  <Form form={form} layout="vertical" onFinish={onSave}>
    <Tabs items={[
      { key: 'path', label: '路径', children: <PathTab /> },
      { key: 'query', label: 'Query', children: <QueryRulesTab /> },
      { key: 'header', label: 'Header', children: <HeaderRulesTab /> },
      { key: 'body', label: 'Body', children: <BodyRuleTab /> },
    ]} />
  </Form>
</Drawer>
```

## State of the Art

| Old Approach (Phase 2) | Phase 3 Approach | Impact |
|------------------------|------------------|--------|
| `Map<method+path, Route>` exact lookup | Linear scan + scored match | Supports overlapping patterns + conditions |
| `UNIQUE(method,path)` + 409 | Duplicate warning only (D-16) | Multi-rule endpoints |
| Fixed 404 only | Catchall mock → global settings → 404 | MATCH-07 |
| Modal create form | Drawer + Tabs | Room for matching rules (D-29) |
| Raw `getRequestURI()` | decode + `//` collapse (D-05) | Encoded paths match |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Query parameter **values** are case-sensitive | Pattern 2 / MATCH-03 | LOW — user can document; easy to flip with `equalsIgnoreCase` |
| A2 | Path length bonus `max(0, 200 - len)` for specificity | Scoring table | LOW — only affects tie buckets; tests lock ordering |
| A3 | `multipart` + body rule ⇒ body dimension fails (not skip dimension) | Pattern 3 | MEDIUM — D-26 allowed either; "fail" is safer (won't accidentally match broad stubs) |
| A4 | Request body max default **1 MiB** (`1048576`) | Pattern 3 / D-25 | LOW — matches `MockConfig.body` `@Size`; configurable via `application.yml` |
| A5 | Global fallback stored as single DB row / settings table | Pattern 4 | LOW — planner chooses entity shape |
| A6 | Regex detection heuristic distinguishes regex from `{param}` paths | Path detection | MEDIUM — ambiguous patterns need save-time validation tests |

## Open Questions (RESOLVED for planning)

1. **Non-JSON body with JSON matchers** → JSON_EQUAL / JSON_SUBSET / JSON_PATH **do not match**; CONTAINS/REGEX run on decoded string (Claude's discretion).
2. **Query value case sensitivity** → **case-sensitive** (A1).
3. **Multipart body** → body rules **fail** when `Content-Type` starts with `multipart/` (A3).
4. **Body over limit** → body dimension fails for rules that need body; WARN log; no OOM.
5. **Dry-run UI** → defer Phase 7; engine sets `request.setAttribute("mockboard.matchedEndpointId", id)` for future LOG-02.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|-------------|-----------|---------|----------|
| JDK 21 toolchain | Backend build/test | ✓ | 21 (pom toolchains) | — |
| Maven + Boot 4.1.0 | Backend | ✓ | 4.1.0 | — |
| Node.js | Frontend build | ✓ | v22.12.0 (frontend-maven-plugin) | — |
| `json-path` 3.0.0 | Body JSONPath | ✓ (Maven Central) | 3.0.0 | — |
| Docker/Podman | `*IT` Testcontainers-PG | ⚠ | — | H2 `*Test` for fast loop; PG on `mvn verify` |
| Playwright | E2E matching scenarios | ✓ | 1.61 | — |

**Missing dependencies with no fallback:** none.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Backend framework | JUnit Jupiter 6 via `spring-boot-starter-test` (AssertJ); `RestClient` @ `RANDOM_PORT`; dual-port `@DynamicPropertySource` pattern from `MockDispatchIT` |
| Backend config | `pom.xml` surefire (`**/*Test.java`, H2) + failsafe (`**/*IT.java`, Testcontainers-PG on `verify`) |
| Frontend framework | Vitest 4.1.9 + Testing Library |
| E2E framework | Playwright 1.61 — extend `e2e/create-call.spec.ts` + new matching specs |
| Quick run (backend) | `mvn -q test` |
| Quick run (frontend) | `cd mock-board-ui && npm test` |
| Full suite | `mvn verify` + `npm test` + `npx playwright test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| MATCH-01 | Concrete method beats `ANY` at same pathSpec | unit | `mvn -q -Dtest=MatchScorerTest test` | ❌ Wave 0 |
| MATCH-02 | `/users/me` beats `/users/{id}`; `*` beats `{param}`; regex loses to literal | unit | `mvn -q -Dtest=PathMatcherTest,MatchScorerTest test` | ❌ Wave 0 |
| MATCH-02 | URL-decode + `//` collapse | unit | `mvn -q -Dtest=PathNormalizerTest test` | ⚠ extend |
| MATCH-03 | Query exact/regex/absent; multi-value OR | unit | `mvn -q -Dtest=QueryMatcherTest test` | ❌ Wave 0 |
| MATCH-04 | Header name case-insensitive | unit | `mvn -q -Dtest=HeaderMatcherTest test` | ❌ Wave 0 |
| MATCH-05 | JSON equal/subset; JSONPath; gzip; charset | unit + integration | `mvn -q -Dtest=BodyMatcherTest test` | ❌ Wave 0 |
| MATCH-06 | Full ordering matrix deterministic | unit | `mvn -q -Dtest=MatchScorerTest test` | ❌ Wave 0 |
| MATCH-07 | Catchall mock → global fallback → 404 | integration | `mvn -q -Dtest=FallbackDispatchIT test` | ❌ Wave 0 |
| LIVE-02 | Save under concurrent mock traffic | integration | `mvn -q -Dtest=LiveReloadConcurrencyIT test` | ❌ Wave 0 |
| MATCH-* | UI Drawer tabs save rules | component + e2e | `npm test` + `npx playwright test e2e/matching.spec.ts` | ❌ Wave 0 |
| D-07 | Duplicate method+path allowed (no 409) | integration | extend `MockEndpointApiTest` | ⚠ extend |
| D-16 | Duplicate confirm (UI) | component | `CreateEndpointDrawer.test.tsx` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `mvn -q test` (backend matchers) and/or `npm test` (Drawer components) — target < 30s.
- **Per wave merge:** `mvn verify` + `npm test`.
- **Phase gate:** full suite green before `/gsd-verify-work`; include concurrency IT + Playwright path-param/query/body scenario.

### Wave 0 Gaps

- [ ] `MatchScorerTest.java` — §ordering examples table (MATCH-06)
- [ ] `PathMatcherTest.java` — exact, `{param}`, `*`, `**`, regex (MATCH-02)
- [ ] `PathNormalizerTest.java` — extend decode + double-slash (D-05)
- [ ] `QueryMatcherTest.java` / `HeaderMatcherTest.java` / `BodyMatcherTest.java`
- [ ] `RoutingTableTest.java` — extend from exact-map to scored match
- [ ] `FallbackDispatchIT.java` — catchall + global settings + default 404 (MATCH-07)
- [ ] `LiveReloadConcurrencyIT.java` — LIVE-02
- [ ] `FlywayMigrationTest` or PG IT — V2 drops index on H2 + PG
- [ ] `CreateEndpointDrawer.test.tsx` + `e2e/matching.spec.ts`
- [ ] `pom.xml` — add `json-path:3.0.0`

## Security Domain

> `security_enforcement: true`, ASVS L1. v1 has no authentication.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Out of scope |
| V3 Session Management | no | Stateless |
| V4 Access Control | partial | Dual-plane isolation unchanged (Phase 2); settings API same admin plane |
| V5 Input Validation | yes | Validate path patterns, regex length, JSON rule size, priority 1–99, method allow-list + `ANY`; reject CRLF in content types |
| V6 Cryptography | no | — |
| V7/V11 Error Handling | yes | Mock plane: safe fallback/404 JSON; no stack traces; body limit → match fail not 500 |
| V12/V13 Data/API | yes | JPA + JSON columns; no raw SQL |
| V14 Configuration | yes | Body buffer cap in `application.yml`; actuator limited |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| ReDoS via user regex (path/query/header/body) | DoS | Max pattern length; simple patterns in tests; document risk; virtual-thread carrier awareness |
| Body buffer bomb (gzip quine / huge upload) | DoS | `request-body-max-bytes` on compressed + decompressed stream |
| CRLF in contentType / headers | Tampering | Existing `@Pattern` on contentType; strip control chars in header values |
| Information leak on match errors | Disclosure | Mock plane never returns matcher internals — fixed bodies only |

## Project Constraints (from CLAUDE.md)

- JDK 21 + Spring Boot 4.1.0; **MVC servlet**, virtual threads enabled.
- **Self-built engine** — borrow WireMock matching *model*, do not embed WireMock library.
- Jackson **3** (`tools.jackson.*`); JsonPath **3.0.0** with Jackson 3 provider.
- H2 `MODE=PostgreSQL` + Flyway; storage seam via JPA.
- React 19 + AntD 6 + Vite 8 frontend.
- Do not use Nashorn, Jackson 2.x APIs, JUnit 4, embedded WireMock/MockServer.

## Sources

### Primary (HIGH confidence)
- Phase 3 `03-CONTEXT.md` — locked decisions (read verbatim)
- Existing codebase: `RoutingTable`, `RouteRegistry`, `PathNormalizer`, `MockDispatchFilter`, `MockConfig`, `MockEndpoint`, `V1__init.sql`
- `.planning/research/ARCHITECTURE.md` — immutable snapshot, matcher chain
- `.planning/research/PITFALLS.md` — Pitfall 5/6/7
- `.planning/phases/02-end-to-end-skeleton/02-RESEARCH.md` — dual-port filter, validation patterns
- Spring `PathPattern` specificity weights — [CITED: docs.spring.io/spring-framework PathPattern]
- Jayway JsonPath 3.0.0 — [CITED: github.com/json-path/JsonPath releases/tag/json-path-3.0.0]
- WireMock priority model — [CITED: wiremock.org/docs/stubbing/]

### Secondary (MEDIUM confidence)
- Spring `PathPatternParser` case sensitivity — Spring Framework reference
- AntD Drawer/Tabs/Form.List — ant.design component docs

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — JsonPath 3.0.0 + Jackson 3 documented; Spring PathPattern on classpath.
- Architecture: **HIGH** — extends proven Phase 2 snapshot; scoring table is custom but test-locked.
- Pitfalls: **HIGH** — PITFALLS.md + Phase 2 mitigations carry forward; ReDoS is MEDIUM.

**Research date:** 2026-06-23
**Valid until:** 2026-07-23
