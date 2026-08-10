import type {
  HeaderMatchType,
  JsonAssertOp,
  MultipartFieldOp,
  QueryMatchType,
} from '../api/endpoints'

const OP_VERB: Record<JsonAssertOp, string> = {
  EXISTS: '存在',
  NOT_EXISTS: '不存在',
  EMPTY: '为空',
  NOT_EMPTY: '非空',
  EQ: '等于',
  CONTAINS: '包含',
  REGEX: '正则',
}

/** Locked MPART-06 / D-03 multipart summary verbs — Chinese Studio only. */
const MULTIPART_OP_VERB: Record<MultipartFieldOp, string> = {
  PRESENT: '存在',
  EQUALS: '等于',
  CONTAINS: '包含',
  FILENAME_EQUALS: '文件名等于',
}

/** Locked D-07 Q/H summary verbs — separate from matchingHelp shortLabels (精确 ≠ 精确值). */
type NamedMatchType = QueryMatchType | HeaderMatchType

type NamedMatchRow = {
  name?: string
  type?: NamedMatchType
  value?: string
}

const PREVIEW_MAX = 24

/** True when assert op requires a value field (D-04). */
export function needsAssertValueField(op?: JsonAssertOp): boolean {
  return op === 'EQ' || op === 'CONTAINS' || op === 'REGEX'
}

/** Truncate value preview for assert summaries (D-06). */
export function truncatePreview(value: string, max = PREVIEW_MAX): string {
  if (value.length <= max) {
    return value
  }
  return `${value.slice(0, max)}…`
}

/**
 * Chinese per-assert summary line (BODY-02 / D-06 / D-07).
 * Blank path → （请填写路径）; locked verbs; EQ/CONTAINS quote truncated preview;
 * REGEX appends pattern without extra quotes; empty value → path + verb only.
 */
export function summarizeBodyAssert(row: {
  path?: string
  op?: JsonAssertOp
  value?: string
}): string {
  if (!row.path?.trim()) {
    return '（请填写路径）'
  }
  const path = row.path.trim()
  const op = row.op ?? 'EXISTS'
  const verb = OP_VERB[op]
  if (needsAssertValueField(op) && row.value) {
    const preview =
      op === 'REGEX' ? truncatePreview(row.value) : `"${truncatePreview(row.value)}"`
    return `${path} ${verb} ${preview}`
  }
  return `${path} ${verb}`
}

/** Join assert row summaries within one group with Chinese 且 (D-11). */
export function summarizeBodyAssertGroup(
  rows: Array<{ path?: string; op?: JsonAssertOp; value?: string }>,
): string {
  if (!rows?.length) {
    return ''
  }
  return rows.map((row) => summarizeBodyAssert(row)).join(' 且 ')
}

/** Join group summaries with Chinese 或 (D-11). */
export function summarizeBodyAssertGroups(
  groups: Array<Array<{ path?: string; op?: JsonAssertOp; value?: string }>>,
): string {
  const parts = groups
    .map((group) => summarizeBodyAssertGroup(group))
    .filter((s) => s.length > 0)
  return parts.join(' 或 ')
}

/**
 * Chinese Query/Header per-row summary (QH-03 / D-07).
 * Blank name → （请填写名称）; EXACT uses 精确 (not Body 等于 / Select 精确值);
 * REGEX bare truncated pattern; PRESENT/ABSENT verb only.
 */
function summarizeNamedMatchRule(scope: 'query' | 'header', row: NamedMatchRow): string {
  if (!row.name?.trim()) {
    return '（请填写名称）'
  }
  const prefix = `${scope}.${row.name.trim()}`
  const type = row.type ?? 'EXACT'
  switch (type) {
    case 'PRESENT':
      return `${prefix} 存在`
    case 'ABSENT':
      return `${prefix} 不存在`
    case 'REGEX':
      return row.value
        ? `${prefix} 正则 ${truncatePreview(row.value)}`
        : `${prefix} 正则`
    case 'EXACT':
    default:
      return row.value
        ? `${prefix} 精确 = "${truncatePreview(row.value)}"`
        : `${prefix} 精确`
  }
}

/** Query rule summary: `query.{name} {verb}[…]` (QH-03 / D-07). */
export function summarizeQueryRule(row: NamedMatchRow): string {
  return summarizeNamedMatchRule('query', row)
}

/** Header rule summary: `header.{name} {verb}[…]` (QH-03 / D-07). */
export function summarizeHeaderRule(row: NamedMatchRow): string {
  return summarizeNamedMatchRule('header', row)
}

/** True when multipart field op requires a value field (D-02). */
export function needsMultipartValueField(op?: MultipartFieldOp): boolean {
  return op === 'EQUALS' || op === 'CONTAINS' || op === 'FILENAME_EQUALS'
}

/**
 * Chinese per-row multipart field summary (MPART-06 / D-03).
 * Blank name → （请填写字段名）; locked verbs 存在/等于/包含/文件名等于;
 * value ops quote truncated preview; empty value → verb only without quotes.
 */
export function summarizeMultipartField(row: {
  name?: string
  op?: MultipartFieldOp
  value?: string
}): string {
  if (!row.name?.trim()) {
    return '（请填写字段名）'
  }
  const prefix = `multipart.${row.name.trim()}`
  const op = row.op ?? 'PRESENT'
  const verb = MULTIPART_OP_VERB[op]
  if (needsMultipartValueField(op) && row.value) {
    return `${prefix} ${verb} "${truncatePreview(row.value)}"`
  }
  return `${prefix} ${verb}`
}
