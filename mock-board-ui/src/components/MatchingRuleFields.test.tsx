import { cleanup, render, screen } from '@testing-library/react'
import { App as AntApp, ConfigProvider, Form } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import type { BodyRule } from '../api/endpoints'
import {
  MatchingRuleFields,
  bodyRuleToForm,
  buildBodyRule,
  needsAssertValueField,
} from './MatchingRuleFields'

afterEach(() => {
  cleanup()
})

function renderMatching(disabled = false) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <Form initialValues={{ responses: [{ id: 'b1' }] }}>
          <MatchingRuleFields prefix={['responses', 0]} disabled={disabled} />
        </Form>
      </AntApp>
    </ConfigProvider>,
  )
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
