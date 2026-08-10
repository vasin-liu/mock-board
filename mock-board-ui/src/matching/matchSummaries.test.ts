import { describe, expect, it } from 'vitest'
import {
  needsMultipartValueField,
  summarizeBodyAssert,
  summarizeBodyAssertGroup,
  summarizeBodyAssertGroups,
  summarizeHeaderRule,
  summarizeMultipartField,
  summarizeQueryRule,
  truncatePreview,
} from './matchSummaries'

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

describe('summarizeBodyAssertGroup / summarizeBodyAssertGroups (D-11)', () => {
  it('joins rows within group with Chinese 且', () => {
    expect(
      summarizeBodyAssertGroup([
        { path: '$.a', op: 'EXISTS' },
        { path: '$.b', op: 'EQ', value: '1' },
      ]),
    ).toBe('$.a 存在 且 $.b 等于 "1"')
  })

  it('joins groups with Chinese 或', () => {
    expect(
      summarizeBodyAssertGroups([
        [{ path: '$.a', op: 'EXISTS' }],
        [{ path: '$.b', op: 'NOT_EMPTY' }],
      ]),
    ).toBe('$.a 存在 或 $.b 非空')
  })

  it('returns empty string for empty group list', () => {
    expect(summarizeBodyAssertGroup([])).toBe('')
    expect(summarizeBodyAssertGroups([])).toBe('')
  })
})

describe('summarizeQueryRule / summarizeHeaderRule (QH-03)', () => {
  it('emits locked EXACT exemplar query.id 精确 = "42"', () => {
    expect(summarizeQueryRule({ name: 'id', type: 'EXACT', value: '42' })).toBe(
      'query.id 精确 = "42"',
    )
  })

  it('emits header PRESENT with 存在 verb', () => {
    expect(summarizeHeaderRule({ name: 'Authorization', type: 'PRESENT' })).toBe(
      'header.Authorization 存在',
    )
  })

  it('appends REGEX bare truncated pattern', () => {
    expect(summarizeQueryRule({ name: 'q', type: 'REGEX', value: '^A' })).toBe(
      'query.q 正则 ^A',
    )
  })

  it('returns blank-name placeholder without throwing', () => {
    expect(summarizeQueryRule({ name: '', type: 'EXACT' })).toBe('（请填写名称）')
    expect(summarizeQueryRule({ name: '   ', type: 'REGEX' })).toBe('（请填写名称）')
    expect(summarizeHeaderRule({ type: 'PRESENT' })).toBe('（请填写名称）')
  })

  it('emits ABSENT verb 不存在', () => {
    expect(summarizeQueryRule({ name: 'debug', type: 'ABSENT' })).toBe(
      'query.debug 不存在',
    )
  })

  it('omits equals and quotes for empty-value EXACT/REGEX', () => {
    expect(summarizeQueryRule({ name: 'x', type: 'EXACT', value: '' })).toBe(
      'query.x 精确',
    )
    expect(summarizeQueryRule({ name: 'x', type: 'EXACT' })).toBe('query.x 精确')
    expect(summarizeQueryRule({ name: 'q', type: 'REGEX', value: '' })).toBe(
      'query.q 正则',
    )
  })

  it('truncates long EXACT value previews at 24 chars', () => {
    const long = 'abcdefghijklmnopqrstuvwxyz'
    expect(truncatePreview(long)).toBe('abcdefghijklmnopqrstuvwx…')
    expect(summarizeQueryRule({ name: 'id', type: 'EXACT', value: long })).toBe(
      'query.id 精确 = "abcdefghijklmnopqrstuvwx…"',
    )
  })

  it('defaults missing type to EXACT', () => {
    expect(summarizeHeaderRule({ name: 'X-Req', value: '1' })).toBe(
      'header.X-Req 精确 = "1"',
    )
  })
})

describe('needsMultipartValueField / summarizeMultipartField (MPART-06 / D-03)', () => {
  it('needsMultipartValueField is true only for EQUALS|CONTAINS|FILENAME_EQUALS', () => {
    expect(needsMultipartValueField('EQUALS')).toBe(true)
    expect(needsMultipartValueField('CONTAINS')).toBe(true)
    expect(needsMultipartValueField('FILENAME_EQUALS')).toBe(true)
    expect(needsMultipartValueField('PRESENT')).toBe(false)
    expect(needsMultipartValueField(undefined)).toBe(false)
  })

  it('returns blank-name placeholder', () => {
    expect(summarizeMultipartField({ name: '', op: 'PRESENT' })).toBe(
      '（请填写字段名）',
    )
    expect(summarizeMultipartField({ name: '   ', op: 'EQUALS' })).toBe(
      '（请填写字段名）',
    )
    expect(summarizeMultipartField({ op: 'PRESENT' })).toBe('（请填写字段名）')
  })

  it('emits locked PRESENT verb', () => {
    expect(summarizeMultipartField({ name: 'token', op: 'PRESENT' })).toBe(
      'multipart.token 存在',
    )
  })

  it('quotes truncated value for EQUALS / CONTAINS / FILENAME_EQUALS', () => {
    expect(
      summarizeMultipartField({ name: 'token', op: 'EQUALS', value: 'abc' }),
    ).toBe('multipart.token 等于 "abc"')
    expect(
      summarizeMultipartField({ name: 'note', op: 'CONTAINS', value: 'mid' }),
    ).toBe('multipart.note 包含 "mid"')
    expect(
      summarizeMultipartField({
        name: 'file',
        op: 'FILENAME_EQUALS',
        value: 'a.pdf',
      }),
    ).toBe('multipart.file 文件名等于 "a.pdf"')
  })

  it('omits quotes when value-needing ops have empty value', () => {
    expect(summarizeMultipartField({ name: 'token', op: 'EQUALS', value: '' })).toBe(
      'multipart.token 等于',
    )
    expect(summarizeMultipartField({ name: 'note', op: 'CONTAINS' })).toBe(
      'multipart.note 包含',
    )
    expect(
      summarizeMultipartField({ name: 'file', op: 'FILENAME_EQUALS', value: '' }),
    ).toBe('multipart.file 文件名等于')
  })

  it('truncates long value previews at 24 chars', () => {
    const long = 'abcdefghijklmnopqrstuvwxyz'
    expect(truncatePreview(long)).toBe('abcdefghijklmnopqrstuvwx…')
    expect(
      summarizeMultipartField({ name: 'x', op: 'EQUALS', value: long }),
    ).toBe('multipart.x 等于 "abcdefghijklmnopqrstuvwx…"')
  })
})
