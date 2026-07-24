# Phase 2: 端到端最小骨架 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-22
**Phase:** 2-端到端最小骨架
**Areas discussed:** 静态响应配置粒度, 未命中分发响应, 管理 UI 范围与技术取向, 即时生效实现深度, 分发匹配语义, 唯一约束

---

## 静态响应配置粒度

| Option | Description | Selected |
|--------|-------------|----------|
| 响应体 + Content-Type | 满足 RESP-04 的 JSON/text/XML/HTML 区分;状态码固定 200,RESP-02/03 留 Phase 4 | ✓ |
| 仅响应体 + 自动推断 Content-Type | UI 最省,但 XML/HTML 区分不可靠 | |
| 响应体 + 状态码 + Content-Type 全可配 | 把 RESP-02 最小形态提前,略微越界 Phase 4 | |

**User's choice:** 响应体 + Content-Type(状态码固定 200)
**Notes:** MockConfig 为 JSON 列(Phase 1 D-01),后续追加状态码/header 无痛,无需提前拉入。

---

## 未命中分发响应

| Option | Description | Selected |
|--------|-------------|----------|
| 固定 404 + 简洁 JSON | 含 method/path 提示,与管理面 ProblemDetail 区分 | ✓ |
| 404 + 纯文本 | | |
| 404 空响应体 | | |
| 复用 ProblemDetail | 全局一致 | |

**User's choice:** 固定 404 + 简洁 JSON
**Notes:** Mock 分发面是数据模拟面,响应应像被模拟的真实接口,不套管理 API 的 RFC 7807 契约。MATCH-07 可配置兜底在 Phase 3 替换此占位。

---

## 管理 UI 范围与技术取向

### 组件库

| Option | Description | Selected |
|--------|-------------|----------|
| Ant Design | 架构研究已选型,表单/表格/搜索开箱即用,后续 UI 阶段持续受益 | ✓ |
| 手写极简 | 纯 CSS 零依赖,Phase 2 最快,后续 UI 阶段要补 | |
| 其它(MUI/shadcn) | | |

### 页面结构与搜索

| Option | Description | Selected |
|--------|-------------|----------|
| 单页 + 前端过滤 | 列表 + 新建表单/弹窗;数据量小即时筛选体验好 | ✓ |
| 分路由 + 后端搜索 | /list、/new;?q= query 参数 | |
| 单页 + 后端搜索 | | |

### 响应体编辑器

| Option | Description | Selected |
|--------|-------------|----------|
| 普通 textarea | Monaco 留 Phase 5(DYN 模板),Phase 2 够用 | ✓ |
| 现在就引入 Monaco | | |

**User's choice:** Ant Design + 单页前端过滤 + textarea
**Notes:** 用成熟组件库铺路后续所有 UI 阶段,但编辑器克制,把 Monaco 留到真正需要的模板阶段。

---

## 即时生效实现深度

| Option | Description | Selected |
|--------|-------------|----------|
| 不可变 RoutingTable + AtomicReference 骨架 | 保存触发重建快照,Mock 面无锁读;架构 Pattern 2 脊柱,Phase 3 不返工 | ✓ |
| 每请求直查库 | 最简、天然即时;Phase 3 再上快照(届时 dispatch 读路径要改写) | |

**User's choice:** 现在就建不可变快照骨架
**Notes:** 接受小成本换取 Phase 3 多维匹配/优先级、Phase 4 多分支、LIVE-02 并发切换的共同挂载点。跨实例 poll(LIVE-02)留 Phase 3。

---

## 分发匹配语义

| Option | Description | Selected |
|--------|-------------|----------|
| 精确 method + 精确 path + 归一化 | 强制前导/、忽略尾部/、大小写敏感;忽略 query string | ✓ |
| 同上但 path 大小写不敏感 | | |
| 严格逐字匹配(尾斜杠敏感、不归一化) | | |

**User's choice:** 精确 method + 精确 path,归一化(前导/、忽略尾部/、大小写敏感),忽略 query string
**Notes:** query 匹配 MATCH-03 在 Phase 3。归一化同时应用于入库 path 与入站请求 path。

---

## 唯一约束

| Option | Description | Selected |
|--------|-------------|----------|
| 保留 UNIQUE(method, path) | 一个 method+path 一条 mock,重复创建返回 409;Phase 3 再放开为多候选+优先级 | ✓ |
| Phase 2 就放开唯一约束 | | |

**User's choice:** 保留 UNIQUE(method, path),冲突返回 409
**Notes:** Phase 3 引入多维匹配 + 显式优先级时再放开为同 method+path 多候选。

---

## Claude's Discretion

- catch-all 落地形态(Filter / RouterFunction / 专用 DispatcherServlet)与挂到 mock.port 连接器的绑定方式
- RoutingTable 内部索引结构(Phase 2 可简单 Map<method+path, branch>)
- 快照重建触发线路(Service 事件 / ApplicationEventPublisher / 直接调用)
- 404 JSON 精确字段集
- AntD 主题/版本与按需加载;前端搜索匹配字段(method/path/描述)

## Deferred Ideas

- 可配置兜底响应(替换固定 404)— Phase 3,MATCH-07
- 多维匹配 + 路径参数/正则 + 优先级,放开唯一约束 — Phase 3,MATCH-01..06
- 状态码/header 配置、多响应分支、接口编辑/删除 — Phase 4,EP-02/03、RESP-01/02/03
- Monaco 编辑器、模板/Faker — Phase 5,DYN-01/02
- 跨实例配置同步与并发安全切换 — Phase 3,LIVE-02
