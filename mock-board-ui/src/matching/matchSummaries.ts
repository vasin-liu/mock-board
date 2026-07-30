import type { JsonAssertOp } from '../api/endpoints'

const OP_VERB: Record<JsonAssertOp, string> = {
  EXISTS: '存在',
  NOT_EXISTS: '不存在',
  EMPTY: '为空',
  NOT_EMPTY: '非空',
  EQ: '等于',
  CONTAINS: '包含',
  REGEX: '正则',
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
