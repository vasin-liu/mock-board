import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import { Button, Flex, Form, Input, Select, Tabs, Typography } from 'antd'
import type {
  BodyAssert,
  BodyMatchType,
  BodyRule,
  HeaderMatchType,
  JsonAssertOp,
  QueryMatchType,
} from '../api/endpoints'
import { needsAssertValueField } from '../matching/matchSummaries'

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

export const QUERY_TYPE_OPTIONS = [
  { value: 'EXACT', label: '精确值' },
  { value: 'REGEX', label: '正则' },
  { value: 'PRESENT', label: '存在' },
  { value: 'ABSENT', label: '不存在' },
]

export const HEADER_TYPE_OPTIONS = QUERY_TYPE_OPTIONS

export const BODY_MODE_OPTIONS = [
  { value: 'JSON_EQUAL', label: 'JSON 完全相等' },
  { value: 'JSON_SUBSET', label: 'JSON 子集/包含结构' },
  { value: 'JSON_PATH', label: 'JSONPath' },
  { value: 'CONTAINS', label: '包含子串' },
  { value: 'REGEX', label: '正则' },
  { value: 'EMPTY_BODY', label: '匹配空 Body' },
]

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
              <Flex key={field.key} gap={12} align="start" style={{ marginBottom: 12 }}>
                <Form.Item
                  {...field}
                  name={[field.name, 'name']}
                  label={nameLabel}
                  rules={[{ required: true, message: `请输入${nameLabel}` }]}
                  style={{ flex: 1, marginBottom: 0 }}
                >
                  <Input placeholder={nameLabel} disabled={disabled} />
                </Form.Item>
                <Form.Item
                  noStyle
                  shouldUpdate={(prev, cur) => {
                    const prevRow = prev.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                    const curRow = cur.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
                    return prevRow?.type !== curRow?.type
                  }}
                >
                  {({ getFieldValue }) => {
                    const type = getFieldValue([...listName, field.name, 'type']) as
                      | QueryMatchType
                      | undefined
                    return (
                      <>
                        <Form.Item
                          {...field}
                          name={[field.name, 'type']}
                          label="匹配方式"
                          initialValue="EXACT"
                          style={{ width: 140, marginBottom: 0 }}
                        >
                          <Select options={QUERY_TYPE_OPTIONS} disabled={disabled} />
                        </Form.Item>
                        {needsValueField(type) ? (
                          <Form.Item
                            {...field}
                            name={[field.name, 'value']}
                            label="值"
                            style={{ flex: 1, marginBottom: 0 }}
                          >
                            <Input
                              disabled={disabled}
                              placeholder={type === 'REGEX' ? '正则表达式' : '期望值'}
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
            ))}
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
      emptyText="未添加 Query 条件 — 点击「添加条件」"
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
      emptyText="未添加 Header 条件 — 点击「添加条件」"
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
  const bodyModePath = [...prefix, 'bodyMode']
  const bodyMode = Form.useWatch(bodyModePath, form) as BodyMode | '' | undefined

  return (
    <>
      <Typography.Paragraph type="secondary">
        未配置 Body 条件时不按 Body 过滤；multipart 请求不支持 Body 匹配
      </Typography.Paragraph>
      <Form.Item name={bodyModePath} label="匹配方式">
        <Select
          allowClear
          placeholder="不配置 Body 条件"
          options={BODY_MODE_OPTIONS}
          disabled={disabled}
        />
      </Form.Item>
      {bodyMode === 'JSON_EQUAL' || bodyMode === 'JSON_SUBSET' ? (
        <>
          {bodyMode === 'JSON_SUBSET' ? (
            <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 8 }}>
              请求 JSON 包含以下结构即命中（忽略 key 顺序）
            </Typography.Text>
          ) : null}
          <Form.Item
            name={[...prefix, 'bodyValue']}
            label="期望 JSON"
            rules={[{ required: true, message: '请输入期望 JSON' }]}
          >
            <Input.TextArea rows={4} placeholder='{"status":"ok"}' disabled={disabled} />
          </Form.Item>
        </>
      ) : null}
      {bodyMode === 'JSON_PATH' ? (
        <Form.Item
          name={[...prefix, 'bodyValue']}
          label="JSONPath 表达式"
          rules={[{ required: true, message: '请输入 JSONPath 表达式' }]}
        >
          <Input placeholder="$.data.id" disabled={disabled} />
        </Form.Item>
      ) : null}
      {bodyMode === 'CONTAINS' ? (
        <Form.Item
          name={[...prefix, 'bodyValue']}
          label="包含子串"
          rules={[{ required: true, message: '请输入要匹配的文本' }]}
        >
          <Input placeholder="要匹配的文本" disabled={disabled} />
        </Form.Item>
      ) : null}
      {bodyMode === 'REGEX' ? (
        <Form.Item
          name={[...prefix, 'bodyValue']}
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
      children: <QueryRuleList prefix={prefix} disabled={disabled} />,
    },
    {
      key: 'header',
      label: 'Header',
      children: <HeaderRuleList prefix={prefix} disabled={disabled} />,
    },
    {
      key: 'body',
      label: 'Body',
      children: <BodyRuleFields prefix={prefix} disabled={disabled} />,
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
