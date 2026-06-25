# Phase 4: 多响应分支与接口编辑 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-24
**Phase:** 4-多响应分支与接口编辑
**Areas discussed:** 分支数据模型, 分支匹配与抉择, 响应配置, 编辑删除交互, 分支 UI 布局, API 形状, 迁移与生效, E2E 验收范围, 分支操作细节, Drawer 结构重组, 列表与搜索, 错误与迁移反馈, 默认分支设标方式

---

## 分支数据模型

| Option | Description | Selected |
|--------|-------------|----------|
| MockConfig 内嵌 responses[] | 一行 mock_endpoint = 一个逻辑接口 | ✓ |
| 新建 response_branch 子表 | 规范化父子表 | |
| 继续一行 = 一个分支 | 最小 schema 变更 | |

**User's choice:** MockConfig.responses[] 内嵌；接口壳共享 method/path/priority；旧数据自动迁移为单分支；分支 UUID + 可选显示名；至少 1 分支；显式默认分支；双层 enabled/description；匹配条件全在分支内；有且仅有一个默认（未指定时自动标第一个）；不设分支数量上限。

---

## 分支匹配与抉择

| Option | Description | Selected |
|--------|-------------|----------|
| 两阶段 dispatch | 先选接口，再选分支 | ✓ |
| 扁平展开 | 每分支独立参与全局排序 | |

**User's choice:** 两阶段；分支 tie-break = 特异性→列表顺序→UUID；默认分支仅兜底；非默认无条件=匹配任意；接口级 priority 保持 Phase 3；禁用分支跳过；拖拽排序；无可用分支时走全局兜底；默认分支条件忽略；ANY 在接口壳；引擎内部记录 branchId。

**Claude's discretion:** 分支特异性权重明细。

---

## 响应配置

| Option | Description | Selected |
|--------|-------------|----------|
| 默认状态码 200 | 延续 Phase 2/3 习惯 | ✓ |
| Content-Type 独立字段 | 与 Header 列表分离 | ✓ |
| Header 动态 key-value 行 | 类似匹配条件 Form.List | ✓ |
| 允许空 body | 支持 204 等 | ✓ |

**User's choice:** 状态码数字输入+常用预设；允许同名 Header 多行（Set-Cookie）；列表新增分支数列；body 继续 TextArea；204+body 软提示；Reason-Phrase 自动生成；每分支内嵌匹配+响应子区。

**Note:** 早期曾选「重复 header key 拒绝」，后改为允许同名多行——以 Set-Cookie 场景为准，完全重复 key+value 仍拒绝。

---

## 编辑删除交互

| Option | Description | Selected |
|--------|-------------|----------|
| 复用 Drawer 预填 | 新建/编辑同一组件 | ✓ |
| Modal.confirm 删接口 | 二次确认 | ✓ |
| PATCH enabled | 列表 Switch 轻量更新 | ✓ |
| 409 提示重载 | 乐观锁冲突 | ✓ |

**User's choice:** 行内编辑/删除图标；有名称分支删除需确认；未保存关闭确认；列表 Switch enabled；编辑重复 path 警告排除自身；Drawer 动态标题；分支卡片头部 Switch；DELETE 204；PUT 返回完整接口+version。

---

## 分支 UI 布局 / Drawer 结构

| Option | Description | Selected |
|--------|-------------|----------|
| 左侧分支列表 + 右侧详情 | 主布局 | ✓ |
| 顶部接口壳 + 下方分支区 | 整体分区 | ✓ |
| 960px Drawer | 侧栏布局宽度（用户跳过两次，按推荐锁定） | ✓ |

**User's choice:** 新建时 1 个默认分支；列表项 = 显示名 + 状态码 Tag；「默认」Tag + 侧栏单选设默认；侧栏底部添加分支；支持复制分支；未命名显示「分支 N」。

---

## API 形状 / 迁移 / E2E

| Area | User's choice |
|------|-------------|
| API | 整包 PUT/PATCH responses[]；客户端生成 branchId |
| 迁移 | 启动时一次性；同 method+path 多行合并；priority 取最小；默认分支=条件最少；启动日志摘要 |
| E2E | 多分支命中；编辑验证；删接口；Switch 禁用 |

---

## 列表与搜索 / 错误反馈

| Area | User's choice |
|------|-------------|
| 搜索 | method/path/接口描述 + 分支显示名 |
| 校验错误 | 字段级映射到 Drawer 区域 |
| 迁移反馈 | 启动日志（非 UI 横幅） |

---

## Claude's Discretion

- 分支特异性权重明细（body > header > query 倾向）
- Drawer 窄屏响应式
- 迁移 description 合并策略
- IndexedRoute/RoutingTable 重构细节
- 复制分支命名后缀

## Deferred Ideas

- 模板/Faker/Monaco（Phase 5）
- 故障注入（Phase 6）
- 日志归因 UI（Phase 7）
- 接口导入导出、整接口克隆
- Reason-Phrase 用户自定义
