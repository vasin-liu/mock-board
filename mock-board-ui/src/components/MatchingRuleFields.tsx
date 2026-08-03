import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import {
  Alert,
  Button,
  Flex,
  Form,
  Input,
  Segmented,
  Select,
  Space,
  Tabs,
  Tooltip,
  Typography,
} from 'antd'
import type { ReactNode } from 'react'
import type {
  BodyAssert,
  BodyMatchType,
  BodyRule,
  HeaderMatchType,
  JsonAssertOp,
  QueryMatchType,
} from '../api/endpoints'
import {
  HEADER_MATCH_TYPE_HELP,
  JSON_ASSERT_OP_HELP,
  QUERY_MATCH_TYPE_HELP,
  formatTooltipTitle,
  getBodyTabHelp,
  getHeaderTabHelp,
  getQueryTabHelp,
  type HelpEntry,
} from '../matching/matchingHelp'
import {
  needsAssertValueField,
  summarizeBodyAssert,
  summarizeHeaderRule,
  summarizeQueryRule,
} from '../matching/matchSummaries'
import { MatchingRulesHelp } from './MatchingRulesHelp'

export type BodyMode =
  | 'JSON_EQUAL'
  | 'JSON_SUBSET'
  | 'JSON_PATH'
  | 'CONTAINS'
  | 'REGEX'
  | 'EMPTY_BODY'

/** Form-only tier — not on the wire (D-01 / D-13). */
export type BodyTier = '' | 'whole' | 'path_assert'

export { needsAssertValueField }

const QUERY_TYPE_ORDER: QueryMatchType[] = ['EXACT', 'REGEX', 'PRESENT', 'ABSENT']
const ASSERT_OP_ORDER: JsonAssertOp[] = [
  'EXISTS',
  'NOT_EXISTS',
  'EMPTY',
  'NOT_EMPTY',
  'EQ',
  'CONTAINS',
  'REGEX',
]

type HelpSelectOption<T extends string> = {
  value: T
  label: string
  title: string
}

function optionsFromHelp<T extends string>(
  order: T[],
  help: Record<T, HelpEntry>,
): HelpSelectOption<T>[] {
  return order.map((value) => {
    const entry = help[value]
    return {
      value,
      label: entry.shortLabel ?? value,
      title: formatTooltipTitle(entry),
    }
  })
}

/** optionRender + native title — Tooltip for hover; title keeps keyboard selection (D-11). */
function helpOptionRender(option: {
  label?: ReactNode
  data?: { title?: string }
}): ReactNode {
  const title = option.data?.title
  return (
    <Tooltip title={title} placement="right">
      <span>{option.label}</span>
    </Tooltip>
  )
}

export const QUERY_TYPE_OPTIONS = optionsFromHelp(QUERY_TYPE_ORDER, QUERY_MATCH_TYPE_HELP)
export const HEADER_TYPE_OPTIONS = optionsFromHelp(QUERY_TYPE_ORDER, HEADER_MATCH_TYPE_HELP)

export const BODY_MODE_OPTIONS = [
  { value: 'JSON_EQUAL', label: 'JSON 完全相等' },
  { value: 'JSON_SUBSET', label: 'JSON 子集/包含结构' },
  { value: 'JSON_PATH', label: '(旧) JSONPath 路径非空' },
  { value: 'CONTAINS', label: '包含子串' },
  { value: 'REGEX', label: '正则' },
  { value: 'EMPTY_BODY', label: '匹配空 Body' },
]

export const ASSERT_OP_OPTIONS = optionsFromHelp(ASSERT_OP_ORDER, JSON_ASSERT_OP_HELP)

export function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}

type RuleListProps = {
  prefix: (string | number)[]
  listKey: 'queryRules' | 'headerRules'
  nameLabel: string
  helperText: string
  emptyText: string
  disabled?: boolean
}

function RuleListFields({
  prefix,
  listKey,
  nameLabel,
  helperText,
  emptyText,
  disabled,
}: RuleListProps) {
  const listName = [...prefix, listKey]

  return (
    <>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 12 }}>
        {helperText}
      </Typography.Paragraph>
      <Form.List name={listName}>
        {(fields, { add, remove }) => (
          <>
            {fields.length === 0 ? (
              <Typography.Text type="secondary">{emptyText}</Typography.Text>
            ) : null}
            {fields.map((field) => (
              <div key={field.key} style={{ marginBottom: 16 }}>
                <Flex gap={12} align="center">
                  <Form.Item
                    {...field}
                    name={[field.name, 'name']}
                    rules={[{ required: true, message: `请输入${nameLabel}` }]}
                    style={{ flex: 1, marginBottom: 0 }}
                  >
                    <Input
                      placeholder={nameLabel}
                      aria-label={nameLabel}
                      disabled={disabled}
                    />
                  </Form.Item>
                  <Form.Item
                    noStyle
                    shouldUpdate={(prev, cur) => {
                      const prevRow =
                        prev.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                      const curRow =
                        cur.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                      return prevRow?.type !== curRow?.type
                    }}
                  >
                    {({ getFieldValue, setFieldValue }) => {
                      const type = getFieldValue([...listName, field.name, 'type']) as
                        | QueryMatchType
                        | undefined
                      const valuePlaceholder = type === 'REGEX' ? '正则表达式' : '期望值'
                      return (
                        <>
                          <Form.Item
                            {...field}
                            name={[field.name, 'type']}
                            initialValue="EXACT"
                            style={{ width: 140, marginBottom: 0 }}
                          >
                            <Select
                              placeholder="匹配方式"
                              options={
                                listKey === 'headerRules'
                                  ? HEADER_TYPE_OPTIONS
                                  : QUERY_TYPE_OPTIONS
                              }
                              optionRender={helpOptionRender}
                              disabled={disabled}
                              onChange={(nextType: QueryMatchType | HeaderMatchType) => {
                                if (!needsValueField(nextType)) {
                                  setFieldValue(
                                    [...listName, field.name, 'value'],
                                    undefined,
                                  )
                                }
                              }}
                            />
                          </Form.Item>
                          {needsValueField(type) ? (
                            <Form.Item
                              {...field}
                              name={[field.name, 'value']}
                              rules={[{ required: true, message: '请输入值' }]}
                              style={{ flex: 1, marginBottom: 0 }}
                            >
                              <Input
                                disabled={disabled}
                                placeholder={valuePlaceholder}
                                aria-label={valuePlaceholder}
                              />
                            </Form.Item>
                          ) : null}
                        </>
                      )
                    }}
                  </Form.Item>
                  <Button
                    type="text"
                    danger
                    icon={<DeleteOutlined />}
                    aria-label="删除条件"
                    disabled={disabled}
                    onClick={() => remove(field.name)}
                  />
                </Flex>
                <Form.Item
                  noStyle
                  shouldUpdate={(prev, cur) => {
                    const prevRow =
                      prev.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                    const curRow =
                      cur.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                    return (
                      prevRow?.name !== curRow?.name ||
                      prevRow?.type !== curRow?.type ||
                      prevRow?.value !== curRow?.value
                    )
                  }}
                >
                  {({ getFieldValue }) => {
                    const row = getFieldValue([...listName, field.name]) as
                      | { name?: string; type?: QueryMatchType | HeaderMatchType; value?: string }
                      | undefined
                    const summary =
                      listKey === 'headerRules'
                        ? summarizeHeaderRule(row ?? {})
                        : summarizeQueryRule(row ?? {})
                    return (
                      <Typography.Text
                        type="secondary"
                        style={{ display: 'block', marginTop: 8 }}
                      >
                        {summary}
                      </Typography.Text>
                    )
                  }}
                </Form.Item>
              </div>
            ))}
            <Space wrap style={{ marginBottom: 8 }}>
              <Button
                size="small"
                disabled={disabled}
                data-testid={`${listKey}-quick-exact`}
                onClick={() => add({ type: 'EXACT' })}
              >
                精确
              </Button>
              <Button
                size="small"
                disabled={disabled}
                data-testid={`${listKey}-quick-present`}
                onClick={() => add({ type: 'PRESENT' })}
              >
                存在
              </Button>
              <Button
                size="small"
                disabled={disabled}
                data-testid={`${listKey}-quick-regex`}
                onClick={() => add({ type: 'REGEX' })}
              >
                正则
              </Button>
            </Space>
            <Button
              type="dashed"
              block
              icon={<PlusOutlined />}
              disabled={disabled}
              onClick={() => add()}
            >
              添加条件
            </Button>
          </>
        )}
      </Form.List>
    </>
  )
}

export function QueryRuleList(props: Omit<RuleListProps, 'listKey' | 'nameLabel' | 'helperText' | 'emptyText'>) {
  return (
    <RuleListFields
      {...props}
      listKey="queryRules"
      nameLabel="参数名"
      helperText="已添加的条件之间为「且」关系；未配置 Query 条件时不按 Query 过滤"
      emptyText="未添加 Query 条件 — 使用上方快捷添加或「添加条件」"
    />
  )
}

export function HeaderRuleList(props: Omit<RuleListProps, 'listKey' | 'nameLabel' | 'helperText' | 'emptyText'>) {
  return (
    <RuleListFields
      {...props}
      listKey="headerRules"
      nameLabel="Header 名"
      helperText="已添加的条件之间为「且」关系；Header 名匹配不区分大小写"
      emptyText="未添加 Header 条件 — 使用上方快捷添加或「添加条件」"
    />
  )
}

export function BodyRuleFields({
  prefix,
  disabled,
}: {
  prefix: (string | number)[]
  disabled?: boolean
}) {
  const form = Form.useFormInstance()
  const bodyTierPath = [...prefix, 'bodyTier']
  const bodyModePath = [...prefix, 'bodyMode']
  const bodyValuePath = [...prefix, 'bodyValue']
  const bodyAssertsPath = [...prefix, 'bodyAsserts']
  const bodyTier = Form.useWatch(bodyTierPath, form) as BodyTier | undefined
  const bodyMode = Form.useWatch(bodyModePath, form) as BodyMode | '' | undefined

  const clearBodyCondition = () => {
    form.setFieldValue(bodyTierPath, '')
    form.setFieldValue(bodyModePath, '')
    form.setFieldValue(bodyValuePath, undefined)
    form.setFieldValue(bodyAssertsPath, [])
  }

  const onTierChange = (next: BodyTier) => {
    form.setFieldValue(bodyTierPath, next)
    if (next === 'whole') {
      form.setFieldValue(bodyAssertsPath, [])
    } else if (next === 'path_assert') {
      form.setFieldValue(bodyModePath, '')
      form.setFieldValue(bodyValuePath, undefined)
    }
  }

  const convertLegacyJsonPath = () => {
    const pathExpr = (form.getFieldValue(bodyValuePath) as string | undefined) ?? ''
    form.setFieldValue(bodyTierPath, 'path_assert')
    form.setFieldValue(bodyAssertsPath, [{ path: pathExpr, op: 'NOT_EMPTY' as JsonAssertOp }])
    form.setFieldValue(bodyModePath, '')
    form.setFieldValue(bodyValuePath, undefined)
  }

  return (
    <>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
        未配置 Body 条件时不按 Body 过滤；multipart 请求不支持 Body 匹配
      </Typography.Paragraph>

      <Form.Item label="Body 匹配方式" style={{ marginBottom: 8 }}>
        <Segmented
          data-testid="body-tier-segmented"
          aria-label="Body 匹配方式"
          value={bodyTier || undefined}
          options={[
            { label: '整段 Body', value: 'whole' },
            { label: '路径断言', value: 'path_assert' },
          ]}
          disabled={disabled}
          onChange={(v) => onTierChange(v as BodyTier)}
        />
      </Form.Item>
      <Form.Item name={bodyTierPath} hidden>
        <Input />
      </Form.Item>

      {bodyTier ? (
        <Button type="link" onClick={clearBodyCondition} disabled={disabled} style={{ paddingLeft: 0, marginBottom: 8 }}>
          清除 Body 条件
        </Button>
      ) : null}

      {bodyTier === 'whole' ? (
        <>
          <Form.Item name={bodyModePath} label="匹配方式">
            <Select
              allowClear
              placeholder="请选择匹配方式"
              options={BODY_MODE_OPTIONS}
              disabled={disabled}
            />
          </Form.Item>

          {bodyMode === 'JSON_PATH' ? (
            <Alert
              type="info"
              showIcon
              style={{ marginBottom: 16 }}
              message="(旧) 路径非空"
              description="当前规则使用旧版 JSONPath 语义：路径解析结果为非 null 且非空字符串/集合/对象时命中。与「存在」「非空」断言含义不同。"
              action={
                <Button
                  type="primary"
                  data-testid="legacy-json-path-convert"
                  disabled={disabled}
                  onClick={convertLegacyJsonPath}
                >
                  转换为路径断言
                </Button>
              }
            />
          ) : null}

          {bodyMode === 'JSON_EQUAL' || bodyMode === 'JSON_SUBSET' ? (
            <>
              {bodyMode === 'JSON_SUBSET' ? (
                <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 8 }}>
                  请求 JSON 包含以下结构即命中（忽略 key 顺序）
                </Typography.Text>
              ) : null}
              <Form.Item
                name={bodyValuePath}
                label="期望 JSON"
                rules={[{ required: true, message: '请输入期望 JSON' }]}
              >
                <Input.TextArea rows={4} placeholder='{"status":"ok"}' disabled={disabled} />
              </Form.Item>
            </>
          ) : null}
          {bodyMode === 'JSON_PATH' ? (
            <Form.Item
              name={bodyValuePath}
              label="JSONPath 表达式"
              rules={[{ required: true, message: '请输入 JSONPath 表达式' }]}
            >
              <Input placeholder="$.data.id" disabled={disabled} />
            </Form.Item>
          ) : null}
          {bodyMode === 'CONTAINS' ? (
            <Form.Item
              name={bodyValuePath}
              label="包含子串"
              rules={[{ required: true, message: '请输入要匹配的文本' }]}
            >
              <Input placeholder="要匹配的文本" disabled={disabled} />
            </Form.Item>
          ) : null}
          {bodyMode === 'REGEX' ? (
            <Form.Item
              name={bodyValuePath}
              label="正则表达式"
              rules={[
                { required: true, message: '请输入正则表达式' },
                { max: 512, message: '正则表达式不能超过 512 字符' },
              ]}
            >
              <Input placeholder="^error.*" disabled={disabled} />
            </Form.Item>
          ) : null}
        </>
      ) : null}

      {bodyTier === 'path_assert' ? (
        <Form.List name={bodyAssertsPath}>
          {(fields, { add, remove }) => (
            <>
              {fields.length === 0 ? (
                <Typography.Text type="secondary">未添加路径断言 — 点击添加</Typography.Text>
              ) : null}
              {fields.map((field) => (
                <div key={field.key} style={{ marginBottom: 16 }}>
                  <Flex gap={12} align="start">
                    <Form.Item
                      {...field}
                      name={[field.name, 'path']}
                      label="路径"
                      rules={[{ required: true, message: '请输入 JSONPath 路径' }]}
                      style={{ flex: 1, marginBottom: 0, minWidth: 120 }}
                    >
                      <Input placeholder="$.user.id" disabled={disabled} />
                    </Form.Item>
                    <Form.Item
                      noStyle
                      shouldUpdate={(prev, cur) => {
                        const prevRow =
                          prev.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
                        const curRow =
                          cur.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
                        return prevRow?.op !== curRow?.op || prevRow?.path !== curRow?.path || prevRow?.value !== curRow?.value
                      }}
                    >
                      {({ getFieldValue, setFieldValue }) => {
                        const op = getFieldValue([
                          ...bodyAssertsPath,
                          field.name,
                          'op',
                        ]) as JsonAssertOp | undefined
                        const showValue = needsAssertValueField(op)
                        return (
                          <>
                            <Form.Item
                              {...field}
                              name={[field.name, 'op']}
                              label="操作符"
                              initialValue="EXISTS"
                              style={{ width: 140, marginBottom: 0 }}
                            >
                              <Select
                                options={ASSERT_OP_OPTIONS}
                                optionRender={helpOptionRender}
                                disabled={disabled}
                                onChange={(nextOp: JsonAssertOp) => {
                                  if (!needsAssertValueField(nextOp)) {
                                    setFieldValue(
                                      [...bodyAssertsPath, field.name, 'value'],
                                      undefined,
                                    )
                                  }
                                }}
                              />
                            </Form.Item>
                            {showValue ? (
                              <Form.Item
                                {...field}
                                name={[field.name, 'value']}
                                label="值"
                                rules={[
                                  { required: true, message: '请输入值' },
                                  ...(op === 'REGEX'
                                    ? [{ max: 512, message: '正则表达式不能超过 512 字符' }]
                                    : []),
                                ]}
                                extra={
                                  op === 'EQ'
                                    ? 'JSON 文本片段：字符串需带引号，如 "u1" 表示字符串 u1（非裸 u1）'
                                    : undefined
                                }
                                style={{ flex: 1, marginBottom: 0 }}
                              >
                                <Input
                                  disabled={disabled}
                                  placeholder={
                                    op === 'EQ'
                                      ? '"u1"、42、true、{"a":1}'
                                      : op === 'CONTAINS'
                                        ? '要匹配的子串'
                                        : '正则表达式（部分匹配）'
                                  }
                                />
                              </Form.Item>
                            ) : null}
                          </>
                        )
                      }}
                    </Form.Item>
                    <Button
                      type="text"
                      danger
                      icon={<DeleteOutlined />}
                      aria-label="删除条件"
                      disabled={disabled}
                      onClick={() => remove(field.name)}
                      style={{ marginTop: 30 }}
                    />
                  </Flex>
                  <Form.Item
                    noStyle
                    shouldUpdate={(prev, cur) => {
                      const prevRow =
                        prev.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
                      const curRow =
                        cur.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
                      return (
                        prevRow?.path !== curRow?.path ||
                        prevRow?.op !== curRow?.op ||
                        prevRow?.value !== curRow?.value
                      )
                    }}
                  >
                    {({ getFieldValue }) => {
                      const row = getFieldValue([...bodyAssertsPath, field.name]) as
                        | { path?: string; op?: JsonAssertOp; value?: string }
                        | undefined
                      return (
                        <Typography.Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
                          {summarizeBodyAssert(row ?? {})}
                        </Typography.Text>
                      )
                    }}
                  </Form.Item>
                </div>
              ))}
              <Button
                type="dashed"
                block
                icon={<PlusOutlined />}
                disabled={disabled}
                onClick={() => add({ path: '', op: 'EXISTS' })}
              >
                添加断言
              </Button>
            </>
          )}
        </Form.List>
      ) : null}
    </>
  )
}

export function MatchingRuleFields({
  prefix,
  disabled,
}: {
  prefix: (string | number)[]
  disabled?: boolean
}) {
  if (disabled) {
    return (
      <Typography.Text type="secondary">
        默认分支不参与条件匹配，仅在其他分支均未命中时返回。
      </Typography.Text>
    )
  }

  const tabItems = [
    {
      key: 'query',
      label: 'Query',
      children: (
        <>
          <MatchingRulesHelp tab="query">{getQueryTabHelp()}</MatchingRulesHelp>
          <QueryRuleList prefix={prefix} disabled={disabled} />
        </>
      ),
    },
    {
      key: 'header',
      label: 'Header',
      children: (
        <>
          <MatchingRulesHelp tab="header">{getHeaderTabHelp()}</MatchingRulesHelp>
          <HeaderRuleList prefix={prefix} disabled={disabled} />
        </>
      ),
    },
    {
      key: 'body',
      label: 'Body',
      children: (
        <>
          <MatchingRulesHelp tab="body">{getBodyTabHelp()}</MatchingRulesHelp>
          <BodyRuleFields prefix={prefix} disabled={disabled} />
        </>
      ),
    },
  ]

  return <Tabs items={tabItems} />
}

export function buildQueryRules(
  rows?: Array<{ name?: string; type?: QueryMatchType; value?: string }>,
) {
  if (!rows?.length) {
    return undefined
  }
  const rules = rows
    .filter((row) => row.name?.trim())
    .filter((row) => !needsValueField(row.type) || row.value != null)
    .map((row) => ({
      name: row.name!.trim(),
      type: row.type ?? 'EXACT',
      value: needsValueField(row.type) ? row.value : undefined,
    }))
  return rules.length > 0 ? rules : undefined
}

export function buildHeaderRules(
  rows?: Array<{ name?: string; type?: HeaderMatchType; value?: string }>,
) {
  if (!rows?.length) {
    return undefined
  }
  const rules = rows
    .filter((row) => row.name?.trim())
    // Drop EXACT/REGEX rows with no value — incomplete rules caused try-match 500 (NPE)
    .filter((row) => !needsValueField(row.type) || row.value != null)
    .map((row) => ({
      name: row.name!.trim(),
      type: (row.type ?? 'EXACT') as HeaderMatchType,
      value: needsValueField(row.type) ? row.value : undefined,
    }))
  return rules.length > 0 ? rules : undefined
}

export function buildBodyRule(
  bodyTier?: BodyTier | null,
  bodyMode?: BodyMode | '',
  bodyValue?: string,
  bodyAsserts?: Array<{ path?: string; op?: JsonAssertOp; value?: string }>,
): BodyRule | undefined {
  if (!bodyTier) {
    return undefined
  }
  if (bodyTier === 'path_assert') {
    const asserts: BodyAssert[] = (bodyAsserts ?? [])
      .filter((row) => row.path?.trim())
      .map((row) => {
        const op = row.op ?? 'EXISTS'
        const assert: BodyAssert = { path: row.path!.trim(), op }
        if (needsAssertValueField(op) && row.value !== undefined) {
          assert.value = row.value
        }
        return assert
      })
    return { type: 'JSON_ASSERT', asserts }
  }
  // whole tier — never emit JSON_ASSERT
  if (!bodyMode) {
    return undefined
  }
  if (bodyMode === 'EMPTY_BODY') {
    return { type: 'JSON_EQUAL' as BodyMatchType, value: null, semanticMode: null }
  }
  const apiType = bodyMode as BodyMatchType
  if (bodyMode === 'JSON_SUBSET') {
    return { type: apiType, value: bodyValue, semanticMode: 'SUBSET' }
  }
  return { type: apiType, value: bodyValue, semanticMode: null }
}

export function bodyRuleToForm(bodyRule?: BodyRule | null): {
  bodyTier?: BodyTier
  bodyMode?: BodyMode | ''
  bodyValue?: string
  bodyAsserts?: BodyAssert[]
} {
  if (!bodyRule) {
    return { bodyTier: '', bodyMode: '', bodyValue: undefined, bodyAsserts: undefined }
  }
  if (bodyRule.type === 'JSON_ASSERT') {
    return {
      bodyTier: 'path_assert',
      bodyMode: '',
      bodyValue: undefined,
      bodyAsserts: bodyRule.asserts ?? [],
    }
  }
  if (bodyRule.value === null && bodyRule.type === 'JSON_EQUAL') {
    return { bodyTier: 'whole', bodyMode: 'EMPTY_BODY' }
  }
  if (bodyRule.semanticMode === 'SUBSET') {
    return {
      bodyTier: 'whole',
      bodyMode: 'JSON_SUBSET',
      bodyValue: bodyRule.value ?? undefined,
    }
  }
  return {
    bodyTier: 'whole',
    bodyMode: bodyRule.type as BodyMode,
    bodyValue: bodyRule.value ?? undefined,
  }
}
