# Phase 9: GraalJS 脚本化响应 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-07
**Phase:** 9-GraalJS 脚本化响应
**Areas discussed:** 脚本返回契约, 请求上下文 API, 脚本失败表现, 保存时校验, 脚本内置能力, UI 三模式切换, 执行超时与资源上限, 编译/缓存策略

---

## 脚本返回契约

| Option | Description | Selected |
|--------|-------------|----------|
| 返回对象 | `return { status, headers, body }`；缺省用分支静态兜底 | ✓ |
| 命令式 API | `context.setStatus(...)` | |
| 仅 body 动态 | 与模板一致，status/headers 静态 | |

**Follow-up decisions:**
- body: string 或 object（object 按 Content-Type 序列化） ✓
- headers: 脚本覆盖同名静态 header ✓
- status 未指定: 分支静态 statusCode ✓
- Content-Type: 脚本 header 优先 → object 默认 JSON → 分支静态 ✓
- null/undefined body → 空响应体 ✓
- 原始值 return → body only；对象 → 完整契约 ✓
- 不支持 async/Promise ✓

---

## 请求上下文 API

| Option | Description | Selected |
|--------|-------------|----------|
| 结构化 request 对象 | method/path/query/headers/body/urlParams/match | ✓ |
| 扁平 helper 函数 | query()/header()/body() | |
| 两者都提供 | request + helper 别名 | |

**Follow-up decisions:**
- body: 解析 JSON + bodyRaw ✓
- match: 扩展含规则摘要 ✓
- header: case-insensitive get ✓
- urlParams: 解码 map ✓
- query 多值: 第一个 ✓
- body 超限: bodyTruncated 标志 ✓
- request 深冻结 ✓

---

## 脚本失败表现

| Option | Description | Selected |
|--------|-------------|----------|
| 对齐模板 500 JSON | `script execution failed` | ✓ |
| 详细 debug 含 stack | 给调用方完整堆栈 | |
| 仅日志详细 | 调用方简短 | |

**Follow-up decisions:**
- 日志: dynamicRenderFailed + failureKind ✓
- 超时: 同 500 JSON ✓
- UI: 调用日志页展示 message + stack 折叠 ✓

---

## 保存时校验

| Option | Description | Selected |
|--------|-------------|----------|
| 语法 + 静态扫描 | 禁止 Java.type 等 | ✓ |
| 仅语法 | Graal parse | |
| 仅运行时 | 不阻断保存 | |

**Follow-up decisions:**
- 无保存时 dry-run；可选测试按钮后续 ✓
- 源码上限 1MB ✓
- 模式切换保留文本 ✓

---

## 脚本内置能力

| Option | Description | Selected |
|--------|-------------|----------|
| 完整 faker 白名单 | 对齐模板 | ✓ |
| 少量 utils | uuid/now only | |
| 无 faker | 用模板做假数据 | |

**Follow-up decisions:**
- faker 全局 + uuid()/now() 快捷函数 ✓
- locale zh_CN ✓
- 禁用 console.log ✓

---

## UI 三模式切换

| Option | Description | Selected |
|--------|-------------|----------|
| Segmented 三项 | 静态/模板/脚本 | ✓ |
| 脚本高级折叠 | 独立入口 | |

**Follow-up decisions:**
- 复用 Monaco 切换 language ✓
- 「脚本」Tag orange ✓
- 脚本 API 速查面板 ✓

---

## 执行超时与资源上限

| Option | Description | Selected |
|--------|-------------|----------|
| 1s 默认超时 | 对齐模板 | ✓ |
| 3s / 5s | 更宽松 | |

**Follow-up decisions:**
- 输出 body 上限 1MB ✓
- 超时仅全局配置 ✓
- 专用 platform bulkhead 池 ✓

---

## 编译/缓存策略

| Option | Description | Selected |
|--------|-------------|----------|
| 缓存 Graal Source | 对齐模板 key | ✓ |
| 不缓存 | 每次解析 | |

**Follow-up decisions:**
- RouteRegistry.rebuild 失效 ✓
- 每请求新建 Context ✓

---

## Claude's Discretion

- 静态扫描危险模式完整列表
- DB 列迁移策略（dynamicRenderFailed）
- Monaco 组件抽象命名
- request.match 摘要字段粒度

## Deferred Ideas

- 端点内「测试脚本」/ 保存时 dry-run
- async/Promise 支持
- per-branch 超时 UI
- console.log 捕获调试
