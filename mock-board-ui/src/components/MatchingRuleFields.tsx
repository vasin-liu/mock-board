import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import {
  Alert,
  Button,
  Card,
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
  MultipartFieldOp,
  MultipartFieldRule,
  QueryMatchType,
} from '../api/endpoints'
import {
  HEADER_MATCH_TYPE_HELP,
  JSON_ASSERT_OP_HELP,
  MULTIPART_FIELD_OP_HELP,
  QUERY_MATCH_TYPE_HELP,
  formatTooltipTitle,
  getBodyTabHelp,
  getHeaderTabHelp,
  getQueryTabHelp,
  type HelpEntry,
} from '../matching/matchingHelp'
import {
  needsAssertValueField,
  needsMultipartValueField,
  summarizeBodyAssert,
  summarizeBodyAssertGroup,
  summarizeHeaderRule,
  summarizeMultipartField,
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
export type BodyTier = '' | 'whole' | 'path_assert' | 'multipart'

export { needsAssertValueField, needsMultipartValueField }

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
const MULTIPART_OP_ORDER: MultipartFieldOp[] = [
  'PRESENT',
  'EQUALS',
  'CONTAINS',
  'FILENAME_EQUALS',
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
export const MULTIPART_FIELD_OP_OPTIONS = optionsFromHelp(
  MULTIPART_OP_ORDER,
  MULTIPART_FIELD_OP_HELP,
)

const MAX_ASSERT_GROUPS = 8
const MAX_ASSERT_ROWS = 32

type AssertRowForm = { path?: string; op?: JsonAssertOp; value?: string }
type MultipartFieldRowForm = {
  name?: string
  op?: MultipartFieldOp
  value?: string
}

function normalizeAssertGroups(
  groups?: Array<Array<AssertRowForm>>,
): BodyAssert[][] {
  return (groups ?? [])
    .map((group) =>
      (group ?? [])
        .filter((row) => row.path?.trim())
        .map((row) => {
          const op = row.op ?? 'EXISTS'
          const assert: BodyAssert = { path: row.path!.trim(), op }
          if (needsAssertValueField(op) && row.value !== undefined) {
            assert.value = row.value
          }
          return assert
        }),
    )
    .filter((group) => group.length > 0)
}

function normalizeMultipartFields(
  fields?: MultipartFieldRowForm[],
): MultipartFieldRule[] {
  return (fields ?? [])
    .filter((row) => row.name?.trim())
    .map((row) => {
      const op = row.op ?? 'PRESENT'
      const rule: MultipartFieldRule = { name: row.name!.trim(), op }
      if (needsMultipartValueField(op) && row.value !== undefined) {
        rule.value = row.value
      }
      return rule
    })
}

function multipartFieldsFormChanged(
  prefix: (string | number)[],
  prev: Record<string, unknown>,
  cur: Record<string, unknown>,
): boolean {
  const idx = prefix[1] as number
  type BranchSlice = { multipartFields?: unknown }
  const prevFields = (prev.responses as BranchSlice[] | undefined)?.[idx]?.multipartFields
  const curFields = (cur.responses as BranchSlice[] | undefined)?.[idx]?.multipartFields
  return JSON.stringify(prevFields) !== JSON.stringify(curFields)
}

function bodyAssertGroupsFormChanged(
  prefix: (string | number)[],
  prev: Record<string, unknown>,
  cur: Record<string, unknown>,
): boolean {
  const idx = prefix[1] as number
  type BranchSlice = { bodyAssertGroups?: unknown }
  const prevGroups = (prev.responses as BranchSlice[] | undefined)?.[idx]?.bodyAssertGroups
  const curGroups = (cur.responses as BranchSlice[] | undefined)?.[idx]?.bodyAssertGroups
  return JSON.stringify(prevGroups) !== JSON.stringify(curGroups)
}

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
  const bodyAssertGroupsPath = [...prefix, 'bodyAssertGroups']
  const multipartFieldsPath = [...prefix, 'multipartFields']
  const bodyTier = Form.useWatch(bodyTierPath, form) as BodyTier | undefined
  const bodyMode = Form.useWatch(bodyModePath, form) as BodyMode | '' | undefined
  const bodyAssertGroups = Form.useWatch(bodyAssertGroupsPath, form) as
    | Array<Array<AssertRowForm>>
    | undefined
  const groupCount = bodyAssertGroups?.length ?? 0
  const totalAssertRows = (bodyAssertGroups ?? []).reduce(
    (sum, group) => sum + (group?.length ?? 0),
    0,
  )

  const clearBodyCondition = () => {
    form.setFieldValue(bodyTierPath, '')
    form.setFieldValue(bodyModePath, '')
    form.setFieldValue(bodyValuePath, undefined)
    form.setFieldValue(bodyAssertGroupsPath, [])
    form.setFieldValue(multipartFieldsPath, [])
  }

  const onTierChange = (next: BodyTier) => {
    form.setFieldValue(bodyTierPath, next)
    if (next === 'whole') {
      form.setFieldValue(bodyAssertGroupsPath, [])
      form.setFieldValue(multipartFieldsPath, [])
    } else if (next === 'path_assert') {
      form.setFieldValue(bodyModePath, '')
      form.setFieldValue(bodyValuePath, undefined)
      form.setFieldValue(multipartFieldsPath, [])
    } else if (next === 'multipart') {
      form.setFieldValue(bodyModePath, '')
      form.setFieldValue(bodyValuePath, undefined)
      form.setFieldValue(bodyAssertGroupsPath, [])
    }
  }

  const convertLegacyJsonPath = () => {
    const pathExpr = (form.getFieldValue(bodyValuePath) as string | undefined) ?? ''
    form.setFieldValue(bodyTierPath, 'path_assert')
    form.setFieldValue(bodyAssertGroupsPath, [
      [{ path: pathExpr, op: 'NOT_EMPTY' as JsonAssertOp }],
    ])
    form.setFieldValue(bodyModePath, '')
    form.setFieldValue(bodyValuePath, undefined)
    form.setFieldValue(multipartFieldsPath, [])
  }

  return (
    <>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
        未配置 Body 条件时不按 Body 过滤；Multipart 字段规则按部件名匹配（非整段原文）
      </Typography.Paragraph>

      <Form.Item label="Body 匹配方式" style={{ marginBottom: 8 }}>
        <Segmented
          data-testid="body-tier-segmented"
          aria-label="Body 匹配方式"
          value={bodyTier || undefined}
          options={[
            { label: '整段 Body', value: 'whole' },
            { label: '路径断言', value: 'path_assert' },
            { label: 'Multipart 字段', value: 'multipart' },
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
        <>
          <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
            同组内多条断言为「且」；不同组之间为「或」（组内且、组间或）。
            <br />
            最多 8 个 OR 组，全部组合计最多 32 条断言（与后台校验一致）。
          </Typography.Paragraph>
          <div data-testid="body-assert-groups">
            <Form.List name={bodyAssertGroupsPath}>
              {(groupFields, { add: addGroup, remove: removeGroup }) => (
                <>
                  {groupFields.length === 0 ? (
                    <Typography.Text type="secondary">
                      未添加路径断言 — 点击下方添加断言或添加 OR 组
                    </Typography.Text>
                  ) : null}
                  {groupFields.map((groupField, groupIndex) => (
                    <div key={groupField.key}>
                      {groupIndex > 0 ? (
                        <Flex
                          justify="center"
                          style={{ margin: '8px 0' }}
                          data-testid={`body-assert-or-divider-${groupIndex - 1}`}
                        >
                          <Typography.Text type="secondary">或</Typography.Text>
                        </Flex>
                      ) : null}
                      <Card
                        size="small"
                        data-testid={`body-assert-group-${groupIndex}`}
                        title={`断言组 ${groupIndex + 1}（组内且）`}
                        style={{ marginBottom: 24 }}
                        extra={
                          groupFields.length >= 2 ? (
                            <Button
                              type="link"
                              danger
                              disabled={disabled}
                              data-testid={`body-assert-delete-group-${groupIndex}`}
                              onClick={() => removeGroup(groupField.name)}
                            >
                              删除组
                            </Button>
                          ) : null
                        }
                      >
                        <Form.List name={[groupField.name]}>
                          {(rowFields, { add: addRow, remove: removeRow }) => (
                            <>
                              {rowFields.length === 0 ? (
                                <Typography.Text type="secondary">
                                  本组暂无断言 — 点击「添加断言」
                                </Typography.Text>
                              ) : null}
                              {rowFields.map((field) => (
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
                                      shouldUpdate={(prev, cur) =>
                                        bodyAssertGroupsFormChanged(prefix, prev, cur)
                                      }
                                    >
                                      {({ getFieldValue, setFieldValue }) => {
                                        const op = (getFieldValue([
                                          ...bodyAssertGroupsPath,
                                          groupField.name,
                                          field.name,
                                          'op',
                                        ]) ?? 'EXISTS') as JsonAssertOp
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
                                                      [
                                                        ...bodyAssertGroupsPath,
                                                        groupField.name,
                                                        field.name,
                                                        'value',
                                                      ],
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
                                                    ? [
                                                        {
                                                          max: 512,
                                                          message: '正则表达式不能超过 512 字符',
                                                        },
                                                      ]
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
                                      onClick={() => removeRow(field.name)}
                                      style={{ marginTop: 30 }}
                                    />
                                  </Flex>
                                  <Form.Item
                                    noStyle
                                    shouldUpdate={(prev, cur) =>
                                      bodyAssertGroupsFormChanged(prefix, prev, cur)
                                    }
                                  >
                                    {({ getFieldValue }) => {
                                      const row = getFieldValue([
                                        ...bodyAssertGroupsPath,
                                        groupField.name,
                                        field.name,
                                      ]) as AssertRowForm | undefined
                                      return (
                                        <Typography.Text
                                          type="secondary"
                                          style={{ display: 'block', marginTop: 8 }}
                                        >
                                          {summarizeBodyAssert(row ?? {})}
                                        </Typography.Text>
                                      )
                                    }}
                                  </Form.Item>
                                </div>
                              ))}
                              <Form.Item
                                noStyle
                                shouldUpdate={(prev, cur) =>
                                  bodyAssertGroupsFormChanged(prefix, prev, cur)
                                }
                              >
                                {({ getFieldValue }) => {
                                  const groupRows = (getFieldValue([
                                    ...bodyAssertGroupsPath,
                                    groupField.name,
                                  ]) ?? []) as AssertRowForm[]
                                  if (groupRows.length < 2) {
                                    return null
                                  }
                                  const groupSummary = summarizeBodyAssertGroup(groupRows)
                                  return groupSummary ? (
                                    <Typography.Text
                                      type="secondary"
                                      style={{ display: 'block', marginBottom: 8 }}
                                    >
                                      {groupSummary}
                                    </Typography.Text>
                                  ) : null
                                }}
                              </Form.Item>
                              <Button
                                type="dashed"
                                block
                                icon={<PlusOutlined />}
                                disabled={disabled || totalAssertRows >= MAX_ASSERT_ROWS}
                                data-testid={`body-assert-add-row-${groupIndex}`}
                                title={
                                  totalAssertRows >= MAX_ASSERT_ROWS
                                    ? '已达 32 条断言上限'
                                    : undefined
                                }
                                onClick={() => addRow({ path: '', op: 'EXISTS' })}
                              >
                                添加断言
                              </Button>
                            </>
                          )}
                        </Form.List>
                      </Card>
                    </div>
                  ))}
                  {groupFields.length === 0 ? (
                    <Button
                      type="dashed"
                      block
                      icon={<PlusOutlined />}
                      disabled={disabled}
                      style={{ marginBottom: 8 }}
                      onClick={() => addGroup([{ path: '', op: 'EXISTS' }])}
                    >
                      添加断言
                    </Button>
                  ) : null}
                  <Button
                    type="dashed"
                    block
                    icon={<PlusOutlined />}
                    disabled={disabled || groupCount >= MAX_ASSERT_GROUPS}
                    data-testid="body-assert-add-or-group"
                    title={
                      groupCount >= MAX_ASSERT_GROUPS ? '已达 8 个 OR 组上限' : undefined
                    }
                    onClick={() => addGroup([{ path: '', op: 'EXISTS' }])}
                  >
                    添加 OR 组
                  </Button>
                </>
              )}
            </Form.List>
          </div>
        </>
      ) : null}

      {bodyTier === 'multipart' ? (
        <>
          <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
            多条字段规则为「且」；同名多部件时取第一个部件
          </Typography.Paragraph>
          <div data-testid="body-multipart-fields">
            <Form.List name={multipartFieldsPath}>
              {(fields, { add, remove }) => (
                <>
                  {fields.length === 0 ? (
                    <Typography.Text type="secondary">
                      未添加 Multipart 字段规则 — 点击「添加字段」
                    </Typography.Text>
                  ) : null}
                  {fields.map((field) => (
                    <div key={field.key} style={{ marginBottom: 16 }}>
                      <Flex gap={12} align="center">
                        <Form.Item
                          {...field}
                          name={[field.name, 'name']}
                          rules={[{ required: true, message: '请输入字段名' }]}
                          style={{ flex: 1, marginBottom: 0 }}
                        >
                          <Input
                            placeholder="字段名"
                            aria-label="字段名"
                            disabled={disabled}
                          />
                        </Form.Item>
                        <Form.Item
                          noStyle
                          shouldUpdate={(prev, cur) =>
                            multipartFieldsFormChanged(prefix, prev, cur)
                          }
                        >
                          {({ getFieldValue, setFieldValue }) => {
                            const op = (getFieldValue([
                              ...multipartFieldsPath,
                              field.name,
                              'op',
                            ]) ?? 'PRESENT') as MultipartFieldOp
                            const showValue = needsMultipartValueField(op)
                            const valuePlaceholder =
                              op === 'FILENAME_EQUALS' ? '期望文件名' : '期望值'
                            return (
                              <>
                                <Form.Item
                                  {...field}
                                  name={[field.name, 'op']}
                                  initialValue="PRESENT"
                                  style={{ width: 140, marginBottom: 0 }}
                                >
                                  <Select
                                    placeholder="操作符"
                                    options={MULTIPART_FIELD_OP_OPTIONS}
                                    optionRender={helpOptionRender}
                                    disabled={disabled}
                                    onChange={(nextOp: MultipartFieldOp) => {
                                      if (!needsMultipartValueField(nextOp)) {
                                        setFieldValue(
                                          [...multipartFieldsPath, field.name, 'value'],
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
                        shouldUpdate={(prev, cur) =>
                          multipartFieldsFormChanged(prefix, prev, cur)
                        }
                      >
                        {({ getFieldValue }) => {
                          const row = getFieldValue([
                            ...multipartFieldsPath,
                            field.name,
                          ]) as MultipartFieldRowForm | undefined
                          return (
                            <Typography.Text
                              type="secondary"
                              style={{ display: 'block', marginTop: 8 }}
                            >
                              {summarizeMultipartField(row ?? {})}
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
                    data-testid="body-multipart-add"
                    onClick={() => add({ name: '', op: 'PRESENT' })}
                  >
                    添加字段
                  </Button>
                </>
              )}
            </Form.List>
          </div>
        </>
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
  bodyAssertGroups?: Array<Array<AssertRowForm>>,
  multipartFields?: MultipartFieldRowForm[],
): BodyRule | undefined {
  if (!bodyTier) {
    return undefined
  }
  if (bodyTier === 'path_assert') {
    const normalized = normalizeAssertGroups(bodyAssertGroups)
    if (normalized.length === 0) {
      return { type: 'JSON_ASSERT', asserts: [] }
    }
    if (normalized.length === 1) {
      return { type: 'JSON_ASSERT', asserts: normalized[0] }
    }
    return { type: 'JSON_ASSERT', assertGroups: normalized }
  }
  if (bodyTier === 'multipart') {
    return {
      type: 'MULTIPART_FIELDS',
      multipartFields: normalizeMultipartFields(multipartFields),
    }
  }
  // whole tier — never emit JSON_ASSERT / MULTIPART_FIELDS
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
  bodyAssertGroups?: BodyAssert[][]
  multipartFields?: MultipartFieldRule[]
} {
  if (!bodyRule) {
    return {
      bodyTier: '',
      bodyMode: '',
      bodyValue: undefined,
      bodyAssertGroups: undefined,
      multipartFields: undefined,
    }
  }
  if (bodyRule.type === 'JSON_ASSERT') {
    const groups =
      bodyRule.assertGroups != null && bodyRule.assertGroups.length > 0
        ? bodyRule.assertGroups
        : [bodyRule.asserts ?? []]
    return {
      bodyTier: 'path_assert',
      bodyMode: '',
      bodyValue: undefined,
      bodyAssertGroups: groups,
      multipartFields: undefined,
    }
  }
  if (bodyRule.type === 'MULTIPART_FIELDS') {
    return {
      bodyTier: 'multipart',
      bodyMode: '',
      bodyValue: undefined,
      bodyAssertGroups: undefined,
      multipartFields: bodyRule.multipartFields ?? [],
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
