import { describe, expect, it } from 'vitest'
import type { HeaderMatchType, JsonAssertOp, QueryMatchType } from '../api/endpoints'
import {
  HEADER_MATCH_TYPE_HELP,
  JSON_ASSERT_OP_HELP,
  QUERY_MATCH_TYPE_HELP,
  formatTooltipTitle,
  getBodyTabHelp,
  getHeaderTabHelp,
  getQueryTabHelp,
} from './matchingHelp'

const ALL_OPS: JsonAssertOp[] = [
  'EXISTS',
  'NOT_EXISTS',
  'EMPTY',
  'NOT_EMPTY',
  'EQ',
  'CONTAINS',
  'REGEX',
]

const ALL_QH: Array<QueryMatchType & HeaderMatchType> = [
  'EXACT',
  'REGEX',
  'PRESENT',
  'ABSENT',
]

describe('matchingHelp enum sync (HELP-02 / D-12)', () => {
  it('every JsonAssertOp has help entry with definition/positive/negative', () => {
    const keys = Object.keys(JSON_ASSERT_OP_HELP).sort()
    expect(keys).toEqual([...ALL_OPS].sort())
    for (const op of ALL_OPS) {
      const entry = JSON_ASSERT_OP_HELP[op]
      expect(entry.definition.trim().length).toBeGreaterThan(0)
      expect(entry.positive.trim().length).toBeGreaterThan(0)
      expect(entry.negative.trim().length).toBeGreaterThan(0)
    }
  })

  it('Query and Header match type help cover EXACT/REGEX/PRESENT/ABSENT', () => {
    expect(Object.keys(QUERY_MATCH_TYPE_HELP).sort()).toEqual([...ALL_QH].sort())
    expect(Object.keys(HEADER_MATCH_TYPE_HELP).sort()).toEqual([...ALL_QH].sort())
    for (const t of ALL_QH) {
      for (const entry of [QUERY_MATCH_TYPE_HELP[t], HEADER_MATCH_TYPE_HELP[t]]) {
        expect(entry.definition.trim().length).toBeGreaterThan(0)
        expect(entry.positive.trim().length).toBeGreaterThan(0)
        expect(entry.negative.trim().length).toBeGreaterThan(0)
      }
    }
  })

  it('critical callouts appear in op and body help copy', () => {
    expect(JSON_ASSERT_OP_HELP.REGEX.definition).toMatch(/find/)
    expect(JSON_ASSERT_OP_HELP.REGEX.definition).toMatch(/matches/)
    expect(JSON_ASSERT_OP_HELP.EMPTY.definition).toMatch(/\[\]/)
    expect(JSON_ASSERT_OP_HELP.EMPTY.definition).toMatch(/\{\}/)
    expect(JSON_ASSERT_OP_HELP.EMPTY.definition).toMatch(/""/)
    expect(JSON_ASSERT_OP_HELP.EXISTS.definition).toMatch(/仍算存在|空对象|空数组|空字符串/)
    expect(JSON_ASSERT_OP_HELP.NOT_EMPTY.definition).toMatch(/JSON_PATH/)
    expect(JSON_ASSERT_OP_HELP.EQ.definition).toMatch(/JSON|引号/)

    const bodyText = JSON.stringify(getBodyTabHelp())
    expect(bodyText).toMatch(/JSON_PATH/)
    expect(bodyText).toMatch(/EXISTS/)
    expect(bodyText).toMatch(/NOT_EMPTY/)
    expect(bodyText).toMatch(/32/)
    expect(bodyText).toMatch(/512/)
    expect(bodyText).toMatch(/multipart/)
    expect(bodyText).toMatch(/组内且、组间或/)
    expect(bodyText).toMatch(/Query \/ Header 条件仍为「且」/)
    expect(bodyText).not.toMatch(/多条断言为「且」/)
    // Phase 24 D-04 invert stub: stale “unsupported” copy must go (plan 02 rewrite).
    expect(JSON.stringify(getBodyTabHelp())).not.toMatch(/不支持 Body 匹配/)
  })

  it('formatTooltipTitle joins definition + checkmarks', () => {
    const title = formatTooltipTitle(JSON_ASSERT_OP_HELP.EMPTY)
    expect(title).toContain(JSON_ASSERT_OP_HELP.EMPTY.definition)
    expect(title).toContain('✓')
    expect(title).toContain('✗')
    expect(title.split('\n')).toHaveLength(3)
  })

  it('tab help getters return React nodes (no HTML injection APIs)', () => {
    expect(getQueryTabHelp()).toBeTruthy()
    expect(getHeaderTabHelp()).toBeTruthy()
    expect(getBodyTabHelp()).toBeTruthy()
    const src = JSON.stringify({
      q: getQueryTabHelp(),
      h: getHeaderTabHelp(),
      b: getBodyTabHelp(),
    })
    expect(src).not.toMatch(/dangerouslySetInnerHTML|innerHTML/)
  })

  it('Query and Header help do not mention 组间或 (D-12)', () => {
    const queryText = JSON.stringify(getQueryTabHelp())
    const headerText = JSON.stringify(getHeaderTabHelp())
    expect(queryText).not.toMatch(/组间或/)
    expect(headerText).not.toMatch(/组间或/)
  })
})
