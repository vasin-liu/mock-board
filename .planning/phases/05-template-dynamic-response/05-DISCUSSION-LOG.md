# Phase 5: 模板化动态响应 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-29
**Phase:** 5-模板化动态响应
**Areas discussed:** 静态 vs 模板、模板语法与 helper、请求上下文、Faker 与内置函数、Monaco 编辑器、错误处理、模板化范围、E2E、缓存与即时生效、API 形状、路径参数捕获、限制与安全、日期格式、分支 UI Tag、测试分层、JSON 输出校验

---

## 静态 vs 模板模式

| Option | Description | Selected |
|--------|-------------|----------|
| 显式 Segmented 切换 | 每分支「静态 / 模板」，默认 static | ✓ |
| 自动检测 `{{` | 含 `{{` 即模板 | |
| 始终模板 | 全部走 Handlebars | |
| `bodyMode` 字段 | `static` \| `template` 存 responses[] | ✓ |
| 现有 body 默认 static | 零迁移 | ✓ |
| 无实时预览 | 保存后 mock 面验证 | ✓ |
| 切换保留 body 文本 | 不清空 | ✓ |
| Content-Type 独立 | 与 bodyMode 无关 | ✓ |

**Notes:** 切换控件在响应体编辑器正上方；新建/复制默认 static。

---

## 模板语法与 helper

| Option | Description | Selected |
|--------|-------------|----------|
| Mockoon Handlebars helper | `{{queryParam}}` `{{body '$.id'}}` 等 | ✓ |
| `{{request.*}}` 点路径 | PROJECT.md 风格 | |
| `{{urlParam 'id'}}` | 命名路径段捕获 | ✓ |
| 核心 helper 集 | method/path/urlParam/query/header/body/now/date/uuid/faker | ✓ |
| JSONPath body | `{{body '$.path'}}` | ✓ |
| header 大小写不敏感 | | ✓ |
| `{{{triple}}}` 原样输出 | | ✓ |
| helper 速查折叠面板 | Drawer 内 | ✓ |

---

## 请求上下文

| Option | Description | Selected |
|--------|-------------|----------|
| 仅 helper，无裸 request 对象 | | ✓ |
| queryParam 取第一个值 | 多值 query | ✓ |
| 非 JSON body 原始字符串 | JSONPath 仅 JSON | ✓ |
| 无 `{{url}}` | v1 | ✓ |
| `{{path}}` 归一化 path | | ✓ |
| 同匹配 body 上限 | | ✓ |
| urlParam 来自匹配结果 | | ✓ |
| 缺失 → 空字符串 | | ✓ |

---

## Faker 与内置函数

| Option | Description | Selected |
|--------|-------------|----------|
| `{{faker 'name.fullName'}}` Mockoon 风格 | | ✓ |
| 常用 provider 子集 | name/internet/phone/address/date/number/lorem/uuid | ✓ |
| v1 无 seed | | ✓ |
| now/date/uuid 内置 | 非 faker | ✓ |
| locale zh_CN | | ✓ |
| 无效 faker → 渲染错误 | | ✓ |
| static 不解析 `{{` | | ✓ |

---

## 日期/时间 helper

| Option | Description | Selected |
|--------|-------------|----------|
| `{{now}}` ISO-8601 UTC | | ✓ |
| `{{date}}` YYYY-MM-DD | | ✓ |
| v1 固定 UTC | | ✓ |
| `{{uuid}}` 标准 v4 字符串 | | ✓ |

---

## Monaco 编辑器

| Option | Description | Selected |
|--------|-------------|----------|
| 仅 template 模式 Monaco | static 仍 TextArea | ✓ |
| Handlebars 语法高亮 | | ✓ |
| ~10 行可增高 | | ✓ |
| 基础 snippet | | ✓ |
| 懒加载 dynamic import | | ✓ |
| Ant Design 浅色主题 | | ✓ |
| 速查面板在 Segmented 下方 | | ✓ |

---

## 错误处理与缓存

| Option | Description | Selected |
|--------|-------------|----------|
| 运行时失败 500 JSON | message 简短 | ✓ |
| 保存时编译校验阻止保存 | ProblemDetail + branchId | ✓ |
| 缓存 key 含 version+hash | 引擎单例服务 | ✓ |
| rebuild 时失效 | dispatch 时渲染 | ✓ |
| static 跳过引擎 | | ✓ |
| ~1s 渲染超时 | | ✓ |

---

## 模板化范围

| Option | Description | Selected |
|--------|-------------|----------|
| 仅响应体 | Header/状态码/兜底 static | ✓ |

---

## E2E / 测试 / UI Tag

| Option | Description | Selected |
|--------|-------------|----------|
| 四条模板旅程 + UI 切换 + 无效保存阻止 + static 回归 | | ✓ |
| helper JUnit 参数化 + IT + E2E | | ✓ |
| 侧栏「模板」geekblue Tag | | ✓ |
| 不校验输出 JSON 合法性 | | ✓ |

---

## API / 路径参数 / 安全

| Option | Description | Selected |
|--------|-------------|----------|
| `responses[].bodyMode` API 字段 | 省略默认 static | ✓ |
| 仅 `{param}` 捕获 urlParam | 解码、多段支持 | ✓ |
| 1MB 上限、helper 白名单、faker provider 白名单 | | ✓ |

---

## Claude's Discretion

- Path 匹配器传递 urlParam map 的实现细节
- 缓存实现与 ProblemDetail 字段映射 UX
- Monaco Handlebars 语言注册
- faker 路径映射表

## Deferred Ideas

- GraalJS 脚本、Header 模板、兜底模板、Faker seed、URL helper、模板预览、JSON 输出校验、正则捕获组
