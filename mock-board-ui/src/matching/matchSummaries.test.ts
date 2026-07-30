import { describe, expect, it } from 'vitest'
import { summarizeBodyAssert, truncatePreview } from './matchSummaries'

describe('summarizeBodyAssert (BODY-02 / D-06 / D-07)', () => {
  it('returns blank-path placeholder', () => {
    expect(summarizeBodyAssert({ path: '', op: 'EXISTS' })).toBe('（请填写路径）')
    expect(summarizeBodyAssert({ path: '   ', op: 'EMPTY' })).toBe('（请填写路径）')
    expect(summarizeBodyAssert({ op: 'EXISTS' })).toBe('（请填写路径）')
  })

  it('emits locked Chinese verbs without value', () => {
    expect(summarizeBodyAssert({ path: '$.items', op: 'EXISTS' })).toBe('$.items 存在')
    expect(summarizeBodyAssert({ path: '$.missing', op: 'NOT_EXISTS' })).toBe(
      '$.missing 不存在',
    )
    expect(summarizeBodyAssert({ path: '$.items', op: 'EMPTY' })).toBe('$.items 为空')
    expect(summarizeBodyAssert({ path: '$.user.id', op: 'NOT_EMPTY' })).toBe(
      '$.user.id 非空',
    )
  })

  it('quotes truncated EQ and CONTAINS previews', () => {
    expect(summarizeBodyAssert({ path: '$.user.id', op: 'EQ', value: 'u1' })).toBe(
      '$.user.id 等于 "u1"',
    )
    expect(summarizeBodyAssert({ path: '$.name', op: 'CONTAINS', value: 'foo' })).toBe(
      '$.name 包含 "foo"',
    )
  })

  it('appends REGEX pattern without extra quotes', () => {
    expect(summarizeBodyAssert({ path: '$.name', op: 'REGEX', value: '^A' })).toBe(
      '$.name 正则 ^A',
    )
  })

  it('omits value preview when value-needing ops have empty value', () => {
    expect(summarizeBodyAssert({ path: '$.user.id', op: 'EQ', value: '' })).toBe(
      '$.user.id 等于',
    )
    expect(summarizeBodyAssert({ path: '$.name', op: 'CONTAINS' })).toBe('$.name 包含')
    expect(summarizeBodyAssert({ path: '$.name', op: 'REGEX', value: '' })).toBe(
      '$.name 正则',
    )
  })

  it('truncates long value previews at 24 chars', () => {
    const long = 'abcdefghijklmnopqrstuvwxyz'
    expect(truncatePreview(long)).toBe('abcdefghijklmnopqrstuvwx…')
    expect(summarizeBodyAssert({ path: '$.x', op: 'EQ', value: long })).toBe(
      '$.x 等于 "abcdefghijklmnopqrstuvwx…"',
    )
  })
})
