import { createElement, type ReactNode } from 'react'
import type {
  HeaderMatchType,
  JsonAssertOp,
  MultipartFieldOp,
  QueryMatchType,
} from '../api/endpoints'

export type HelpEntry = {
  shortLabel?: string
  definition: string
  positive: string
  negative: string
}

/** Multiline tooltip title: definition + ✓ positive + ✗ negative (D-11). */
export function formatTooltipTitle(entry: HelpEntry): string {
  return `${entry.definition}\n✓ ${entry.positive}\n✗ ${entry.negative}`
}

export const JSON_ASSERT_OP_HELP: Record<JsonAssertOp, HelpEntry> = {
  EXISTS: {
    shortLabel: '存在',
    definition:
      '路径存在且值不为 JSON null；空对象、空数组、空字符串仍算存在。',
    positive: '{"a":{}} / {"a":[]} / {"a":""} 命中',
    negative: '路径缺失或 {"a":null} 不命中',
  },
  NOT_EXISTS: {
    shortLabel: '不存在',
    definition: '路径缺失或值为 JSON null 时命中。',
    positive: '缺失路径或 {"a":null} 命中',
    negative: '{"a":1} 等已有非 null 值不命中',
  },
  EMPTY: {
    shortLabel: '为空',
    definition: '仅 []、{}、"" 三种空形态算为空（不含 null / 数字 / 布尔）。',
    positive: '路径上为 [] / {} / "" 命中',
    negative: '数字、布尔或非空集合/字符串不命中',
  },
  NOT_EMPTY: {
    shortLabel: '非空',
    definition:
      '路径上为非空字符串/集合/对象，或数字/布尔；最接近旧版 JSON_PATH 非空语义。',
    positive: '非空字符串/集合/对象，或数字/布尔命中',
    negative: '[] / {} / "" / null / 缺失不命中',
  },
  EQ: {
    shortLabel: '等于',
    definition:
      '与期望 JSON 文本片段做 JsonNode 相等；字符串须带引号（线缆如 "\\"u1\\""）。',
    positive: '值 "\\"u1\\"" 匹配字符串 u1；值 42 匹配数字 42',
    negative: '"\\"42\\""（字符串）不等于 42（数字）',
  },
  CONTAINS: {
    shortLabel: '包含',
    definition: '字符串子串包含，或数组包含元素；目标为对象时软未命中。',
    positive: '字符串含子串，或数组含该元素命中',
    negative: '无子串/无元素，或目标为对象不命中',
  },
  REGEX: {
    shortLabel: '正则',
    definition: '对字符串做正则 find（部分匹配），不是完整 matches()。',
    positive: '模式在更长字符串中找到即命中（find）',
    negative: '找不到匹配片段则不命中（非全串 matches）',
  },
}

export const QUERY_MATCH_TYPE_HELP: Record<QueryMatchType, HelpEntry> = {
  EXACT: {
    shortLabel: '精确值',
    definition: 'Query 参数值必须与期望字符串完全相等。',
    positive: '?id=42 且期望 42 命中',
    negative: '?id=420 不命中',
  },
  REGEX: {
    shortLabel: '正则',
    definition: 'Query 参数值按正则匹配（部分/模式由引擎实现决定）。',
    positive: '值匹配正则表达式命中',
    negative: '值不匹配正则不命中',
  },
  PRESENT: {
    shortLabel: '存在',
    definition: '只要该 Query 参数名出现即可（不比较值）。',
    positive: '?token= 或 ?token=x 均命中',
    negative: '完全没有该参数名不命中',
  },
  ABSENT: {
    shortLabel: '不存在',
    definition: '请求中不得出现该 Query 参数名。',
    positive: '无该参数名命中',
    negative: '出现该参数名（即使空值）不命中',
  },
}

export const HEADER_MATCH_TYPE_HELP: Record<HeaderMatchType, HelpEntry> = {
  EXACT: {
    shortLabel: '精确值',
    definition: 'Header 值必须与期望字符串完全相等（Header 名不区分大小写）。',
    positive: 'Authorization: Bearer x 且期望相同命中',
    negative: '值不同不命中',
  },
  REGEX: {
    shortLabel: '正则',
    definition: 'Header 值按正则匹配；Header 名不区分大小写。',
    positive: '值匹配正则命中',
    negative: '值不匹配正则不命中',
  },
  PRESENT: {
    shortLabel: '存在',
    definition: '只要该 Header 名出现即可（名匹配不区分大小写）。',
    positive: '存在该 Header（任意值）命中',
    negative: '缺少该 Header 不命中',
  },
  ABSENT: {
    shortLabel: '不存在',
    definition: '请求中不得出现该 Header 名（名匹配不区分大小写）。',
    positive: '无该 Header 命中',
    negative: '出现该 Header 不命中',
  },
}

/** Multipart field ops — 1:1 with engine MultipartFieldOp (D-03, D-11). */
export const MULTIPART_FIELD_OP_HELP: Record<MultipartFieldOp, HelpEntry> = {
  PRESENT: {
    shortLabel: '存在',
    definition: '部件名存在即可（文本或文件部件均算）。',
    positive: '字段 token 为文本部件或文件部件均命中',
    negative: '请求中无该部件名不命中',
  },
  EQUALS: {
    shortLabel: '等于',
    definition: '仅文本部件；与 textValue 完全相等；文件部件不命中。',
    positive: 'token 文本值等于 "abc" 命中',
    negative: '值不同、文件部件或其它字段名不命中',
  },
  CONTAINS: {
    shortLabel: '包含',
    definition:
      '仅文本部件子串包含；禁止理解为对整段 multipart MIME / boundary 原文做 CONTAINS。',
    positive: 'note 文本含 "mid"（如 pre-mid-post）命中',
    negative: '无子串或文件部件不命中',
  },
  FILENAME_EQUALS: {
    shortLabel: '文件名等于',
    definition: '仅文件部件；submittedFilename 精确相等；文本部件不命中。',
    positive: 'file 提交文件名等于 "a.pdf" 命中',
    negative: '文件名不同或文本部件不命中',
  },
}

function section(title: string, lines: string[]): ReactNode {
  return createElement(
    'div',
    { key: title, style: { marginBottom: 12 } },
    createElement('div', { style: { fontWeight: 600, marginBottom: 4 } }, title),
    ...lines.map((line, i) =>
      createElement('div', { key: i, style: { marginBottom: 2 } }, line),
    ),
  )
}

function helpShell(...children: ReactNode[]): ReactNode {
  return createElement('div', { style: { fontSize: 13, padding: '0 4px' } }, ...children)
}

/** Query tab Collapse body (HELP-01 topics). */
export function getQueryTabHelp(): ReactNode {
  return helpShell(
    section('条件关系', [
      '同一分支下多条 Query 条件为「且」（AND）：全部命中才算 Query 维度通过。',
      '未添加任何 Query 条件时，不按 Query 过滤。',
    ]),
    section('匹配方式', [
      '精确值：参数值完全相等。',
      '正则：按正则匹配参数值。',
      '存在 / 不存在：只看参数名是否出现，不比较值。',
      '各类型的正反例见「匹配方式」下拉里的提示（definition + ✓ / ✗）。',
    ]),
  )
}

/** Header tab Collapse body (HELP-01 topics). */
export function getHeaderTabHelp(): ReactNode {
  return helpShell(
    section('条件关系', [
      '同一分支下多条 Header 条件为「且」（AND）。',
      'Header 名匹配不区分大小写。',
      '未添加任何 Header 条件时，不按 Header 过滤。',
    ]),
    section('匹配方式', [
      '精确值 / 正则 / 存在 / 不存在 语义与 Query 类似，作用于 Header。',
      '各类型的正反例见「匹配方式」下拉里的提示。',
    ]),
  )
}

/** Body tab Collapse body (HELP-01 topics + multipart MPART-06 / D-04). */
export function getBodyTabHelp(): ReactNode {
  return helpShell(
    section('三种 Body 匹配方式', [
      '「整段 Body」：对整个请求体做 JSON 相等/子集、子串、正则或空 Body 等匹配。',
      '「路径断言」：按 JSONPath 逐条断言（线缆 type=JSON_ASSERT）。',
      '「Multipart 字段」：按部件名匹配字段规则（线缆 type=MULTIPART_FIELDS），非整段原文。',
      '未配置 Body 条件时不按 Body 过滤。',
    ]),
    section('条件关系', [
      '「路径断言」按 JSONPath 逐条校验（线缆 type=JSON_ASSERT）。',
      '同一断言组内多条为「且」；不同断言组之间为「或」（组内且、组间或）。',
      'Query / Header 条件仍为「且」，不会变成「或」。',
      '仅配置一个断言组且保存时，线缆与 v2.1 单组 asserts[] 兼容。',
      '最多 8 个 OR 组，全部组合计最多 32 条断言；REGEX 断言值最长 512 字符（与后台校验一致）。',
    ]),
    section('Multipart 字段', [
      '多条字段规则为「且」（AND）；同名多部件时取第一个部件（first-part-wins）。',
      '仅按部件名匹配；算子仅 PRESENT / EQUALS / CONTAINS / FILENAME_EQUALS（正反例见算子下拉提示）。',
      '上限：最多 32 个部件；单部件文本/值不超过 64KiB；合计不超过请求 Body 上限；超限为软未命中（soft miss），不抛 HTTP 413。',
      '不做文件二进制内容相等；不对整段 multipart MIME / boundary 原文做 CONTAINS；Studio 不支持粘贴原始 MIME。',
    ]),
    section('旧版 JSON_PATH vs EXISTS vs NOT_EMPTY', [
      '旧版 JSON_PATH（路径非空）在 [] / {} / "" 上未命中，与 EXISTS 不同：EXISTS 对空集合/空字符串仍算存在。',
      'NOT_EMPTY 最接近旧版 JSON_PATH 的非空语义；可将旧规则「转换为路径断言」。',
      '各算子正反例见算子下拉里的提示（含 REGEX find、EMPTY 仅 []/{}/""、EQ JSON 文本片段）。',
    ]),
  )
}
