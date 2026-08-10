import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider, Form } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import type { BodyRule } from '../api/endpoints'
import {
  BODY_MODE_OPTIONS,
  MULTIPART_FIELD_OP_OPTIONS,
  MatchingRuleFields,
  bodyRuleToForm,
  buildBodyRule,
  buildHeaderRules,
  buildQueryRules,
  needsAssertValueField,
  needsMultipartValueField,
} from './MatchingRuleFields'

afterEach(() => {
  cleanup()
})

function renderMatching(disabled = false, initial?: Record<string, unknown>) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <Form initialValues={{ responses: [{ id: 'b1', ...initial }] }}>
          <MatchingRuleFields prefix={['responses', 0]} disabled={disabled} />
        </Form>
      </AntApp>
    </ConfigProvider>,
  )
}

async function openBodyTab() {
  const user = userEvent.setup()
  await user.click(screen.getByRole('tab', { name: 'Body' }))
  return user
}

describe('needsAssertValueField', () => {
  it('is true only for EQ|CONTAINS|REGEX', () => {
    expect(needsAssertValueField('EQ')).toBe(true)
    expect(needsAssertValueField('CONTAINS')).toBe(true)
    expect(needsAssertValueField('REGEX')).toBe(true)
    expect(needsAssertValueField('EXISTS')).toBe(false)
    expect(needsAssertValueField('NOT_EXISTS')).toBe(false)
    expect(needsAssertValueField('EMPTY')).toBe(false)
    expect(needsAssertValueField('NOT_EMPTY')).toBe(false)
    expect(needsAssertValueField(undefined)).toBe(false)
  })
})

describe('mapper buildBodyRule / bodyRuleToForm', () => {
  it('mapper: path_assert round-trips JSON_ASSERT asserts without value/semanticMode', () => {
    const built = buildBodyRule('path_assert', 'JSON_EQUAL', '{"x":1}', [
      [
        { path: '$.user.id', op: 'EXISTS' },
        { path: '$.name', op: 'EQ', value: '"u1"' },
        { path: '$.flag', op: 'EMPTY', value: 'should-strip' },
      ],
    ])
    expect(built).toEqual({
      type: 'JSON_ASSERT',
      asserts: [
        { path: '$.user.id', op: 'EXISTS' },
        { path: '$.name', op: 'EQ', value: '"u1"' },
        { path: '$.flag', op: 'EMPTY' },
      ],
    })
    expect(built).not.toHaveProperty('value')
    expect(built).not.toHaveProperty('semanticMode')
    expect(built).not.toHaveProperty('assertGroups')

    const form = bodyRuleToForm(built)
    expect(form.bodyTier).toBe('path_assert')
    expect(form.bodyMode).toBe('')
    expect(form.bodyAssertGroups).toEqual([
      [
        { path: '$.user.id', op: 'EXISTS' },
        { path: '$.name', op: 'EQ', value: '"u1"' },
        { path: '$.flag', op: 'EMPTY' },
      ],
    ])
  })

  it('mapper: D-03 single non-empty group saves flat asserts only', () => {
    const built = buildBodyRule('path_assert', undefined, undefined, [
      [
        { path: '$.a', op: 'EXISTS' },
        { path: '$.b', op: 'EQ', value: '"1"' },
      ],
    ])
    expect(built).toEqual({
      type: 'JSON_ASSERT',
      asserts: [
        { path: '$.a', op: 'EXISTS' },
        { path: '$.b', op: 'EQ', value: '"1"' },
      ],
    })
    expect(built).not.toHaveProperty('assertGroups')
  })

  it('mapper: D-03 two groups saves assertGroups only without flat asserts', () => {
    const built = buildBodyRule('path_assert', undefined, undefined, [
      [{ path: '$.a', op: 'EXISTS' }],
      [{ path: '$.b', op: 'NOT_EMPTY' }],
    ])
    expect(built).toEqual({
      type: 'JSON_ASSERT',
      assertGroups: [
        [{ path: '$.a', op: 'EXISTS' }],
        [{ path: '$.b', op: 'NOT_EMPTY' }],
      ],
    })
    expect(built).not.toHaveProperty('asserts')
  })

  it('mapper: bodyRuleToForm flat asserts wraps as single bodyAssertGroups entry', () => {
    const form = bodyRuleToForm({
      type: 'JSON_ASSERT',
      asserts: [{ path: '$.a', op: 'EXISTS' }],
    })
    expect(form.bodyAssertGroups).toEqual([[{ path: '$.a', op: 'EXISTS' }]])
  })

  it('mapper: bodyRuleToForm assertGroups maps N groups', () => {
    const form = bodyRuleToForm({
      type: 'JSON_ASSERT',
      assertGroups: [
        [{ path: '$.a', op: 'EXISTS' }],
        [{ path: '$.b', op: 'NOT_EMPTY' }],
      ],
    })
    expect(form.bodyAssertGroups).toEqual([
      [{ path: '$.a', op: 'EXISTS' }],
      [{ path: '$.b', op: 'NOT_EMPTY' }],
    ])
  })

  it('mapper: whole JSON_PATH unchanged', () => {
    const built = buildBodyRule('whole', 'JSON_PATH', '$.data.id')
    expect(built).toEqual({
      type: 'JSON_PATH',
      value: '$.data.id',
      semanticMode: null,
    })
    const form = bodyRuleToForm(built)
    expect(form).toEqual({
      bodyTier: 'whole',
      bodyMode: 'JSON_PATH',
      bodyValue: '$.data.id',
    })
  })

  it('mapper: empty tier undefined', () => {
    expect(buildBodyRule('', 'JSON_EQUAL', '{}')).toBeUndefined()
    expect(buildBodyRule(undefined, 'JSON_PATH', '$.a')).toBeUndefined()
    expect(bodyRuleToForm(undefined)).toEqual({
      bodyTier: '',
      bodyMode: '',
      bodyValue: undefined,
      bodyAssertGroups: undefined,
      multipartFields: undefined,
    })
  })

  it('mapper: asserts omit blank paths', () => {
    const built = buildBodyRule('path_assert', undefined, undefined, [
      [
        { path: '', op: 'EXISTS' },
        { path: '   ', op: 'EQ', value: '1' },
        { path: '$.ok', op: 'NOT_EMPTY' },
      ],
    ])
    expect(built).toEqual({
      type: 'JSON_ASSERT',
      asserts: [{ path: '$.ok', op: 'NOT_EMPTY' }],
    })
  })

  it('mapper: whole tier never emits JSON_ASSERT', () => {
    const rule = buildBodyRule('whole', 'JSON_SUBSET', '{"a":1}') as BodyRule
    expect(rule.type).toBe('JSON_SUBSET')
    expect(rule.type).not.toBe('JSON_ASSERT')
  })

  it('mapper: bodyRuleToForm(JSON_ASSERT) sets bodyTier path_assert', () => {
    const form = bodyRuleToForm({
      type: 'JSON_ASSERT',
      asserts: [{ path: '$.a', op: 'EXISTS' }],
    })
    expect(form.bodyTier).toBe('path_assert')
  })

  it('mapper: multipart round-trips MULTIPART_FIELDS without asserts/value', () => {
    const built = buildBodyRule('multipart', 'JSON_EQUAL', '{"x":1}', [[{ path: '$.a', op: 'EXISTS' }]], [
      { name: 'token', op: 'PRESENT', value: 'leftover' },
      { name: 'note', op: 'EQUALS', value: 'abc' },
      { name: 'file', op: 'FILENAME_EQUALS', value: 'a.pdf' },
      { name: '', op: 'CONTAINS', value: 'skip' },
    ])
    expect(built).toEqual({
      type: 'MULTIPART_FIELDS',
      multipartFields: [
        { name: 'token', op: 'PRESENT' },
        { name: 'note', op: 'EQUALS', value: 'abc' },
        { name: 'file', op: 'FILENAME_EQUALS', value: 'a.pdf' },
      ],
    })
    expect(built).not.toHaveProperty('asserts')
    expect(built).not.toHaveProperty('assertGroups')
    expect(built).not.toHaveProperty('value')
    expect(built).not.toHaveProperty('semanticMode')

    const form = bodyRuleToForm(built)
    expect(form.bodyTier).toBe('multipart')
    expect(form.bodyMode).toBe('')
    expect(form.multipartFields).toEqual([
      { name: 'token', op: 'PRESENT' },
      { name: 'note', op: 'EQUALS', value: 'abc' },
      { name: 'file', op: 'FILENAME_EQUALS', value: 'a.pdf' },
    ])
  })

  it('mapper: bodyRuleToForm(MULTIPART_FIELDS) sets bodyTier multipart', () => {
    const form = bodyRuleToForm({
      type: 'MULTIPART_FIELDS',
      multipartFields: [{ name: 'token', op: 'PRESENT' }],
    })
    expect(form.bodyTier).toBe('multipart')
    expect(form.multipartFields).toEqual([{ name: 'token', op: 'PRESENT' }])
  })

  it('mapper: multipart op options exclude FILENAME_CONTAINS', () => {
    expect(MULTIPART_FIELD_OP_OPTIONS.map((o) => o.value)).toEqual([
      'PRESENT',
      'EQUALS',
      'CONTAINS',
      'FILENAME_EQUALS',
    ])
    expect(MULTIPART_FIELD_OP_OPTIONS.map((o) => o.value)).not.toContain(
      'FILENAME_CONTAINS',
    )
  })
})

describe('needsMultipartValueField', () => {
  it('is true only for EQUALS|CONTAINS|FILENAME_EQUALS', () => {
    expect(needsMultipartValueField('EQUALS')).toBe(true)
    expect(needsMultipartValueField('CONTAINS')).toBe(true)
    expect(needsMultipartValueField('FILENAME_EQUALS')).toBe(true)
    expect(needsMultipartValueField('PRESENT')).toBe(false)
    expect(needsMultipartValueField(undefined)).toBe(false)
  })
})

describe('MatchingRuleFields disabled', () => {
  it('shows static default-branch copy without body tier UI', () => {
    renderMatching(true)
    expect(
      screen.getByText('默认分支不参与条件匹配，仅在其他分支均未命中时返回。'),
    ).toBeInTheDocument()
    expect(screen.queryByTestId('body-tier-segmented')).not.toBeInTheDocument()
  })

  it('匹配规则说明: disabled MatchingRuleFields hides help panels', () => {
    renderMatching(true)
    expect(screen.queryByTestId('matching-rules-help-query')).not.toBeInTheDocument()
    expect(screen.queryByTestId('matching-rules-help-header')).not.toBeInTheDocument()
    expect(screen.queryByTestId('matching-rules-help-body')).not.toBeInTheDocument()
  })
})

describe('匹配规则说明', () => {
  it('匹配规则说明: panels on Q/H/B start collapsed and expand on click', async () => {
    renderMatching()
    const user = userEvent.setup()

    expect(screen.getByTestId('matching-rules-help-query')).toBeInTheDocument()
    expect(
      screen.queryByText(/同一分支下多条 Query 条件为「且」/),
    ).not.toBeInTheDocument()

    await user.click(
      within(screen.getByTestId('matching-rules-help-query')).getByText('匹配规则说明'),
    )
    expect(
      await screen.findByText(/同一分支下多条 Query 条件为「且」/),
    ).toBeVisible()

    await user.click(screen.getByRole('tab', { name: 'Header' }))
    expect(screen.getByTestId('matching-rules-help-header')).toBeInTheDocument()
    expect(
      screen.queryByText(/同一分支下多条 Header 条件为「且」/),
    ).not.toBeInTheDocument()
    await user.click(
      within(screen.getByTestId('matching-rules-help-header')).getByText('匹配规则说明'),
    )
    expect(await screen.findByText(/同一分支下多条 Header 条件为「且」/)).toBeVisible()

    await user.click(screen.getByRole('tab', { name: 'Body' }))
    expect(screen.getByTestId('matching-rules-help-body')).toBeInTheDocument()
    expect(
      screen.queryByText(/旧版 JSON_PATH（路径非空）/),
    ).not.toBeInTheDocument()
    await user.click(
      within(screen.getByTestId('matching-rules-help-body')).getByText('匹配规则说明'),
    )
    expect(await screen.findByText(/旧版 JSON_PATH（路径非空）/)).toBeVisible()
  })
})

describe('操作符 tooltip', () => {
  async function openVisibleSelectDropdown(
    user: ReturnType<typeof userEvent.setup>,
    triggerText: string,
  ) {
    await user.click(screen.getByText(triggerText))
    await waitFor(() => {
      expect(
        document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)'),
      ).toBeTruthy()
    })
    return document.querySelector(
      '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
    ) as HTMLElement
  }

  it('操作符: assert Select shows Chinese short labels from matchingHelp', async () => {
    renderMatching(false, {
      bodyTier: 'path_assert',
      bodyAssertGroups: [[{ path: '$.a', op: 'EXISTS' }]],
    })
    const user = await openBodyTab()
    const portal = await openVisibleSelectDropdown(user, '存在')
    expect(within(portal).getByText('不存在')).toBeInTheDocument()
    expect(within(portal).getByText('为空')).toBeInTheDocument()
    expect(within(portal).getByText('非空')).toBeInTheDocument()
    expect(within(portal).getByText('等于')).toBeInTheDocument()
    expect(within(portal).getByText('包含')).toBeInTheDocument()
    expect(within(portal).getByText('正则')).toBeInTheDocument()
    const existsOpt = within(portal).getByText('存在').closest('.ant-select-item-option')
    expect(existsOpt?.getAttribute('title') ?? '').toMatch(/路径存在/)
  })

  it('tooltip: Query 匹配方式 options use matchingHelp short labels', async () => {
    renderMatching(false, {
      queryRules: [{ name: 'id', type: 'EXACT', value: '1' }],
    })
    const user = userEvent.setup()
    const portal = await openVisibleSelectDropdown(user, '精确值')
    expect(within(portal).getByText('正则')).toBeInTheDocument()
    expect(within(portal).getByText('存在')).toBeInTheDocument()
    expect(within(portal).getByText('不存在')).toBeInTheDocument()
    const exactOpt = within(portal).getByText('精确值').closest('.ant-select-item-option')
    expect(exactOpt?.getAttribute('title') ?? '').toMatch(/完全相等/)
  })
})

describe('body assert UI', () => {
  it('body assert: intro contains 组内且、组间或', async () => {
    renderMatching(false, { bodyTier: 'path_assert' })
    await openBodyTab()
    expect(screen.getByText(/组内且、组间或/)).toBeInTheDocument()
  })

  it('body section helper documents multipart field matching (no 不支持)', async () => {
    renderMatching()
    await openBodyTab()
    expect(
      screen.getByText(
        /未配置 Body 条件时不按 Body 过滤；Multipart 字段规则按部件名匹配（非整段原文）/,
      ),
    ).toBeInTheDocument()
    expect(screen.queryByText(/不支持 Body 匹配/)).not.toBeInTheDocument()
  })

  it('body Segmented shows three tiers including Multipart 字段', async () => {
    renderMatching()
    await openBodyTab()
    const segmented = screen.getByTestId('body-tier-segmented')
    expect(within(segmented).getByText('整段 Body')).toBeInTheDocument()
    expect(within(segmented).getByText('路径断言')).toBeInTheDocument()
    expect(within(segmented).getByText('Multipart 字段')).toBeInTheDocument()
  })

  it('multipart: add row, PRESENT hides value, summary uses locked verbs', async () => {
    renderMatching()
    const user = await openBodyTab()
    await user.click(screen.getByText('Multipart 字段'))
    expect(
      screen.getByText(/未添加 Multipart 字段规则 — 点击「添加字段」/),
    ).toBeInTheDocument()
    expect(
      screen.getByText(/多条字段规则为「且」；同名多部件时取第一个部件/),
    ).toBeInTheDocument()

    await user.click(screen.getByTestId('body-multipart-add'))
    expect(screen.getByTestId('body-multipart-fields')).toBeInTheDocument()
    expect(screen.queryByPlaceholderText('期望值')).not.toBeInTheDocument()
    expect(screen.queryByPlaceholderText('期望文件名')).not.toBeInTheDocument()

    await user.type(screen.getByPlaceholderText('字段名'), 'token')
    expect(await screen.findByText('multipart.token 存在')).toBeInTheDocument()

    await user.click(screen.getByText('存在'))
    await user.click(await screen.findByText('等于'))
    expect(await screen.findByPlaceholderText('期望值')).toBeInTheDocument()
    await user.type(screen.getByPlaceholderText('期望值'), 'abc')
    expect(await screen.findByText('multipart.token 等于 "abc"')).toBeInTheDocument()
  })

  it('multipart: PRESENT clears value when switching from EQUALS', async () => {
    renderMatching(false, {
      bodyTier: 'multipart',
      multipartFields: [{ name: 'token', op: 'EQUALS', value: 'stale-mpart' }],
    })
    const user = await openBodyTab()
    expect(screen.getByDisplayValue('stale-mpart')).toBeInTheDocument()

    await user.click(screen.getByText('等于'))
    await waitFor(() => {
      expect(
        document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)'),
      ).toBeTruthy()
    })
    const portal = document.querySelector(
      '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
    ) as HTMLElement
    await user.click(within(portal).getByText('存在'))

    await waitFor(() => {
      expect(screen.queryByPlaceholderText('期望值')).not.toBeInTheDocument()
      expect(screen.queryByDisplayValue('stale-mpart')).not.toBeInTheDocument()
    })
    expect(screen.getByText('multipart.token 存在')).toBeInTheDocument()
  })

  it('multipart: switching tier clears opposing fields', async () => {
    renderMatching(false, {
      bodyTier: 'whole',
      bodyMode: 'CONTAINS',
      bodyValue: 'hello-mpart',
      bodyAssertGroups: [],
      multipartFields: [],
    })
    const user = await openBodyTab()
    expect(screen.getByDisplayValue('hello-mpart')).toBeInTheDocument()

    await user.click(screen.getByText('Multipart 字段'))
    expect(screen.queryByDisplayValue('hello-mpart')).not.toBeInTheDocument()
    expect(screen.getByTestId('body-multipart-add')).toBeInTheDocument()

    await user.click(screen.getByTestId('body-multipart-add'))
    await user.type(screen.getByPlaceholderText('字段名'), 'token')
    expect(await screen.findByText('multipart.token 存在')).toBeInTheDocument()

    await user.click(screen.getByText('路径断言'))
    expect(screen.queryByText('multipart.token 存在')).not.toBeInTheDocument()
    expect(screen.queryByTestId('body-multipart-add')).not.toBeInTheDocument()
    expect(
      screen.getByText(/未添加路径断言 — 点击下方添加断言或添加 OR 组/),
    ).toBeInTheDocument()

    await user.click(screen.getByText('Multipart 字段'))
    expect(screen.queryByPlaceholderText('$.user.id')).not.toBeInTheDocument()
    expect(
      screen.getByText(/未添加 Multipart 字段规则 — 点击「添加字段」/),
    ).toBeInTheDocument()
  })

  it('body assert: select 路径断言, add row, see Chinese summary', async () => {
    renderMatching()
    const user = await openBodyTab()
    expect(screen.getByTestId('body-tier-segmented')).toBeInTheDocument()

    await user.click(screen.getByText('路径断言'))
    expect(
      screen.getByText(/未添加路径断言 — 点击下方添加断言或添加 OR 组/),
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /添加断言/ }))
    const pathInput = screen.getByPlaceholderText('$.user.id')
    await user.type(pathInput, '$.items')
    expect(await screen.findByText('$.items 存在')).toBeInTheDocument()
  })

  it('body assert: value hidden for EXISTS and shown for EQ', async () => {
    renderMatching(false, {
      bodyTier: 'path_assert',
      bodyAssertGroups: [[{ path: '$.a', op: 'EXISTS' }]],
    })
    const user = await openBodyTab()
    expect(screen.queryByLabelText('值')).not.toBeInTheDocument()
    expect(screen.getByText('$.a 存在')).toBeInTheDocument()

    await user.click(screen.getByText('存在'))
    await user.click(await screen.findByText('等于'))
    expect(await screen.findByLabelText('值')).toBeInTheDocument()
    expect(screen.getByPlaceholderText(/"u1"/)).toBeInTheDocument()
  })

  it('body assert: switching tier clears opposing fields', async () => {
    renderMatching(false, {
      bodyTier: 'whole',
      bodyMode: 'CONTAINS',
      bodyValue: 'hello',
      bodyAssertGroups: [],
    })
    const user = await openBodyTab()
    expect(screen.getByDisplayValue('hello')).toBeInTheDocument()

    await user.click(screen.getByText('路径断言'))
    expect(screen.queryByDisplayValue('hello')).not.toBeInTheDocument()
    expect(
      screen.getByText(/未添加路径断言 — 点击下方添加断言或添加 OR 组/),
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /添加断言/ }))
    await user.type(screen.getByPlaceholderText('$.user.id'), '$.x')
    expect(await screen.findByText('$.x 存在')).toBeInTheDocument()

    await user.click(screen.getByText('整段 Body'))
    expect(screen.queryByText('$.x 存在')).not.toBeInTheDocument()
    expect(screen.queryByPlaceholderText('$.user.id')).not.toBeInTheDocument()
  })

  it('body assert: JSON_ASSERT not listed in whole-body type Select', async () => {
    renderMatching(false, { bodyTier: 'whole' })
    await openBodyTab()
    expect(BODY_MODE_OPTIONS.map((o) => o.value)).not.toContain('JSON_ASSERT')
    expect(BODY_MODE_OPTIONS.find((o) => o.value === 'JSON_PATH')?.label).toBe(
      '(旧) JSONPath 路径非空',
    )
    expect(screen.getByText('请选择匹配方式')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^添加断言$/ })).not.toBeInTheDocument()
  })
})

describe('body assert OR groups (D-10 / UI-SPEC)', () => {
  it('add second group via 添加 OR 组 shows two Cards and 或 divider', async () => {
    renderMatching(false, {
      bodyTier: 'path_assert',
      bodyAssertGroups: [[{ path: '$.a', op: 'EXISTS' }]],
    })
    const user = await openBodyTab()
    expect(screen.getByTestId('body-assert-group-0')).toBeInTheDocument()
    expect(screen.queryByTestId('body-assert-or-divider-0')).not.toBeInTheDocument()
    expect(screen.queryByTestId('body-assert-delete-group-0')).not.toBeInTheDocument()

    await user.click(screen.getByTestId('body-assert-add-or-group'))
    expect(screen.getByTestId('body-assert-group-1')).toBeInTheDocument()
    expect(screen.getByTestId('body-assert-or-divider-0')).toBeInTheDocument()
    expect(screen.getByText('或')).toBeInTheDocument()
  })

  it('delete group control visible only when ≥2 groups (UI-SPEC #5)', async () => {
    renderMatching(false, {
      bodyTier: 'path_assert',
      bodyAssertGroups: [[{ path: '$.a', op: 'EXISTS' }]],
    })
    const user = await openBodyTab()
    expect(screen.queryByTestId('body-assert-delete-group-0')).not.toBeInTheDocument()

    await user.click(screen.getByTestId('body-assert-add-or-group'))
    expect(screen.getByTestId('body-assert-delete-group-0')).toBeInTheDocument()
    expect(screen.getByTestId('body-assert-delete-group-1')).toBeInTheDocument()

    await user.click(screen.getByTestId('body-assert-delete-group-1'))
    await waitFor(() => {
      expect(screen.queryByTestId('body-assert-delete-group-1')).not.toBeInTheDocument()
    })
    expect(screen.queryByTestId('body-assert-delete-group-0')).not.toBeInTheDocument()
    expect(screen.getByTestId('body-assert-group-0')).toBeInTheDocument()
  })
})

describe('JSON_PATH convert', () => {
  it('JSON_PATH convert: shows Alert and converts to NOT_EMPTY without auto-convert on load', async () => {
    renderMatching(false, {
      bodyTier: 'whole',
      bodyMode: 'JSON_PATH',
      bodyValue: '$.legacy.path',
    })
    const user = await openBodyTab()
    expect(screen.getByText('(旧) 路径非空')).toBeInTheDocument()
    expect(screen.getByDisplayValue('$.legacy.path')).toBeInTheDocument()
    expect(screen.getByTestId('body-tier-segmented')).toBeInTheDocument()
    expect(screen.getByTestId('legacy-json-path-convert')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^添加断言$/ })).not.toBeInTheDocument()

    await user.click(screen.getByTestId('legacy-json-path-convert'))
    expect(await screen.findByRole('button', { name: /添加断言/ })).toBeInTheDocument()
    expect(screen.getByDisplayValue('$.legacy.path')).toBeInTheDocument()
    expect(await screen.findByText('$.legacy.path 非空')).toBeInTheDocument()
    expect(screen.queryByText('(旧) 路径非空')).not.toBeInTheDocument()
  })
})

describe('QH-01 compact Query/Header rows', () => {
  it('QH-01: EXACT row shows 期望值 placeholder and 参数名 (compact)', () => {
    renderMatching(false, {
      queryRules: [{ name: 'id', type: 'EXACT', value: '42' }],
    })
    expect(screen.getByPlaceholderText('期望值')).toBeInTheDocument()
    expect(screen.getByPlaceholderText('参数名')).toBeInTheDocument()
  })

  it('QH-01: PRESENT hides value placeholders', () => {
    renderMatching(false, {
      queryRules: [{ name: 'token', type: 'PRESENT' }],
    })
    expect(screen.queryByPlaceholderText('期望值')).not.toBeInTheDocument()
    expect(screen.queryByPlaceholderText('正则表达式')).not.toBeInTheDocument()
    expect(screen.getByPlaceholderText('参数名')).toBeInTheDocument()
  })

  it('QH-01: EXACT → PRESENT clears stored value when switching back', async () => {
    renderMatching(false, {
      queryRules: [{ name: 'id', type: 'EXACT', value: 'stale-qh-value-99' }],
    })
    const user = userEvent.setup()
    expect(screen.getByDisplayValue('stale-qh-value-99')).toBeInTheDocument()

    const typeSelect = screen.getByRole('combobox')
    await user.click(typeSelect)
    await waitFor(() => {
      expect(
        document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)'),
      ).toBeTruthy()
    })
    let portal = document.querySelector(
      '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
    ) as HTMLElement
    await user.click(within(portal).getByText('存在'))

    await waitFor(() => {
      expect(screen.queryByPlaceholderText('期望值')).not.toBeInTheDocument()
      expect(screen.queryByDisplayValue('stale-qh-value-99')).not.toBeInTheDocument()
    })

    await user.click(typeSelect)
    await waitFor(() => {
      expect(
        document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)'),
      ).toBeTruthy()
    })
    portal = document.querySelector(
      '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
    ) as HTMLElement
    await user.click(within(portal).getByText('精确值'))

    const valueInput = await screen.findByPlaceholderText('期望值')
    expect(valueInput).toHaveValue('')
    expect(screen.queryByDisplayValue('stale-qh-value-99')).not.toBeInTheDocument()
  })
})

describe('QH-02 quick-add presets', () => {
  it('QH-02: queryRules-quick-exact inserts EXACT row with 精确值 and 期望值', async () => {
    renderMatching()
    const user = userEvent.setup()
    await user.click(screen.getByTestId('queryRules-quick-exact'))
    expect(await screen.findByPlaceholderText('期望值')).toBeInTheDocument()
    expect(screen.getByText('精确值')).toBeInTheDocument()
  })

  it('QH-02: queryRules-quick-present hides value; summary contains 存在', async () => {
    renderMatching()
    const user = userEvent.setup()
    await user.click(screen.getByTestId('queryRules-quick-present'))
    expect(screen.queryByPlaceholderText('期望值')).not.toBeInTheDocument()
    expect(screen.queryByPlaceholderText('正则表达式')).not.toBeInTheDocument()
    await user.type(screen.getByPlaceholderText('参数名'), 'token')
    expect(await screen.findByText('query.token 存在')).toBeInTheDocument()
  })

  it('QH-02: headerRules-quick-exact on Header tab', async () => {
    renderMatching()
    const user = userEvent.setup()
    await user.click(screen.getByRole('tab', { name: 'Header' }))
    expect(screen.getByTestId('headerRules-quick-exact')).toBeInTheDocument()
    await user.click(screen.getByTestId('headerRules-quick-exact'))
    expect(await screen.findByPlaceholderText('期望值')).toBeInTheDocument()
  })
})

describe('QH-03 under-row Chinese summaries', () => {
  it('QH-03: locked EXACT summary query.id 精确 = "42"', async () => {
    renderMatching(false, {
      queryRules: [{ name: 'id', type: 'EXACT', value: '42' }],
    })
    expect(await screen.findByText('query.id 精确 = "42"')).toBeInTheDocument()
  })
})

describe('D-10 buildQueryRules / buildHeaderRules omit-value (QH)', () => {
  it('D-10: buildQueryRules omits leftover value for PRESENT/ABSENT; keeps EXACT/REGEX', () => {
    const rules = buildQueryRules([
      { name: 'id', type: 'PRESENT', value: 'leftover' },
      { name: 'gone', type: 'ABSENT', value: 'stale' },
      { name: 'exact', type: 'EXACT', value: '42' },
      { name: 're', type: 'REGEX', value: '^a+' },
    ])
    expect(rules).toEqual([
      { name: 'id', type: 'PRESENT', value: undefined },
      { name: 'gone', type: 'ABSENT', value: undefined },
      { name: 'exact', type: 'EXACT', value: '42' },
      { name: 're', type: 'REGEX', value: '^a+' },
    ])
  })

  it('D-10: buildHeaderRules omits leftover value for PRESENT/ABSENT; keeps EXACT/REGEX', () => {
    const rules = buildHeaderRules([
      { name: 'X-Token', type: 'PRESENT', value: 'leftover' },
      { name: 'X-Gone', type: 'ABSENT', value: 'stale' },
      { name: 'Authorization', type: 'EXACT', value: 'Bearer x' },
      { name: 'Accept', type: 'REGEX', value: 'json' },
    ])
    expect(rules).toEqual([
      { name: 'X-Token', type: 'PRESENT', value: undefined },
      { name: 'X-Gone', type: 'ABSENT', value: undefined },
      { name: 'Authorization', type: 'EXACT', value: 'Bearer x' },
      { name: 'Accept', type: 'REGEX', value: 'json' },
    ])
  })

  it('drops EXACT/REGEX header rows with undefined value (try-match draft safety)', () => {
    const rules = buildHeaderRules([
      { name: 'test', type: 'EXACT', value: undefined },
      { name: 'ok', type: 'EXACT', value: '123' },
      { name: 're', type: 'REGEX' },
    ])
    expect(rules).toEqual([{ name: 'ok', type: 'EXACT', value: '123' }])
  })
})
