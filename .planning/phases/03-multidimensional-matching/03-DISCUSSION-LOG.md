# Phase 3: 多维匹配引擎与优先级 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-23
**Phase:** 3-多维匹配引擎与优先级
**Areas discussed:** 路径匹配语法, 优先级与冲突消解, Query/Header/Body 条件, 无匹配兜底, 匹配规则 UI

---

## 路径匹配语法

| Option | Description | Selected |
|--------|-------------|----------|
| WireMock 单字段 | 一个 path 输入框自动识别精确/参数/正则/通配 | ✓ |
| 显式模式下拉 | path 旁选择精确/参数/正则模式 | |
| Claude 决定 | research 权衡 | |

**User's choice:** WireMock 单字段；正则以 `/` 开头完整 pattern；Phase 3 不捕获路径变量；重叠用特异性+priority+uuid；严格 D-11+decode+折叠双斜杠；大小写敏感；放开 UNIQUE；Ant `*`/`**`；保存校验+内联示例；path 不含 query；ANY+per-method 两层筛选；列表 path 类型标签；允许 `/`。

---

## 优先级与冲突消解

| Option | Description | Selected |
|--------|-------------|----------|
| 数字越小越优先 | WireMock 惯例，默认 5，范围 1–99 | ✓ |
| 数字越大越优先 | 直观但与现有 schema 不一致 | |
| 列表默认按 priority 排序 | | |
| 列表默认按更新时间 | | ✓ |

**User's choice:** 越小越优先；UI 预设+精确数字；uuid tie-break；WireMock 式特异性；同 path 保存确认；disabled 不参与；显示 priority 列；dry-run 交 Claude（倾向 Phase 7 UI）。

---

## Query / Header / Body 条件

| Option | Description | Selected |
|--------|-------------|----------|
| AND 组合 | 已配置维度全部满足 | ✓ |
| Query/Header 精确+正则+absent | 动态行 | ✓ |
| Body 全模式 | JSON 语义/JSONPath/包含/正则 | ✓ |
| Body 上限 1MB 固定 | | |
| 全局可配置 body 上限 | | ✓ |

**User's choice:** AND；gzip 解码；JSON 相等+子集两种模式；multipart 不支持；UTF-8+charset；多值 query 任一命中；非 JSON / query 大小写 / config JSON 形状交 Claude。

---

## 无匹配兜底（MATCH-07）

| Option | Description | Selected |
|--------|-------------|----------|
| 全局 + ANY /** catchall mock | 两层兜底 | ✓ |
| 仅全局设置 | | |
| status+body+Content-Type 可配 | | ✓ |
| 未配置保持 D-03 404 JSON | | ✓ |
| catchall mock 优先于全局设置 | | ✓ |
| 全局设置独立页 | | ✓ |

---

## 匹配规则 UI

| Option | Description | Selected |
|--------|-------------|----------|
| Tab 布局 | Path/Query/Header/Body | ✓ |
| 宽 Drawer 编辑 | | ✓ |
| 新建即全量匹配 Tab | | ✓ |
| 无高级 JSON 模式 | | ✓ |
| 保存 toast + 重复 path 提示 | | ✓ |
| Method 含 ANY | | ✓ |

---

## Claude's Discretion

- 特异性评分明细与非 JSON body 的 JSON matcher 行为
- Query 值大小写默认策略
- MockConfig 规则 JSON schema 与 body 上限默认值
- Dry-run UI：建议 Phase 7，引擎可记录胜者供日志

## Deferred Ideas

见 CONTEXT.md `<deferred>` — Phase 4/5/7 能力、multipart、多实例同步等。
