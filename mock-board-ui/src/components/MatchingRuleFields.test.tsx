import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider, Form } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import type { BodyRule } from '../api/endpoints'
import {
  BODY_MODE_OPTIONS,
  MatchingRuleFields,
  bodyRuleToForm,
  buildBodyRule,
  needsAssertValueField,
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
      { path: '$.user.id', op: 'EXISTS' },
      { path: '$.name', op: 'EQ', value: '"u1"' },
      { path: '$.flag', op: 'EMPTY', value: 'should-strip' },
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

    const form = bodyRuleToForm(built)
    expect(form.bodyTier).toBe('path_assert')
    expect(form.bodyMode).toBe('')
    expect(form.bodyAsserts).toEqual(built!.asserts)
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
      bodyAsserts: undefined,
    })
  })

  it('mapper: asserts omit blank paths', () => {
    const built = buildBodyRule('path_assert', undefined, undefined, [
      { path: '', op: 'EXISTS' },
      { path: '   ', op: 'EQ', value: '1' },
      { path: '$.ok', op: 'NOT_EMPTY' },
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
})

describe('MatchingRuleFields disabled', () => {
  it('shows static default-branch copy without body tier UI', () => {
    renderMatching(true)
    expect(
      screen.getByText('默认分支不参与条件匹配，仅在其他分支均未命中时返回。'),
    ).toBeInTheDocument()
    expect(screen.queryByTestId('body-tier-segmented')).not.toBeInTheDocument()
  })
})

describe('body assert UI', () => {
  it('body assert: select 路径断言, add row, see Chinese summary', async () => {
    renderMatching()
    const user = await openBodyTab()
    expect(screen.getByTestId('body-tier-segmented')).toBeInTheDocument()

    await user.click(screen.getByText('路径断言'))
    expect(screen.getByText('未添加路径断言 — 点击添加')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /添加断言/ }))
    const pathInput = screen.getByPlaceholderText('$.user.id')
    await user.type(pathInput, '$.items')
    expect(await screen.findByText('$.items 存在')).toBeInTheDocument()
  })

  it('body assert: value hidden for EXISTS and shown for EQ', async () => {
    renderMatching(false, {
      bodyTier: 'path_assert',
      bodyAsserts: [{ path: '$.a', op: 'EXISTS' }],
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
      bodyAsserts: [],
    })
    const user = await openBodyTab()
    expect(screen.getByDisplayValue('hello')).toBeInTheDocument()

    await user.click(screen.getByText('路径断言'))
    expect(screen.queryByDisplayValue('hello')).not.toBeInTheDocument()
    expect(screen.getByText('未添加路径断言 — 点击添加')).toBeInTheDocument()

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
    // Whole-body Select is present; path assert list is not
    expect(screen.getByText('请选择匹配方式')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /添加断言/ })).not.toBeInTheDocument()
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
    // still whole tier — no auto-convert
    expect(screen.queryByText('添加断言')).not.toBeInTheDocument()

    await user.click(screen.getByTestId('legacy-json-path-convert'))
    expect(await screen.findByRole('button', { name: /添加断言/ })).toBeInTheDocument()
    expect(screen.getByDisplayValue('$.legacy.path')).toBeInTheDocument()
    expect(await screen.findByText('$.legacy.path 非空')).toBeInTheDocument()
    expect(screen.queryByText('(旧) 路径非空')).not.toBeInTheDocument()
  })
})
