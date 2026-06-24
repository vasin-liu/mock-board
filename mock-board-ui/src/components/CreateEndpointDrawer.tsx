import { useState } from 'react'
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import {
  App,
  Button,
  Drawer,
  Flex,
  Form,
  Input,
  InputNumber,
  Modal,
  Select,
  Segmented,
  Tabs,
  Typography,
} from 'antd'
import {
  createEndpoint,
  type BodyMatchType,
  type BodyRule,
  type Endpoint,
  type HeaderMatchType,
  type HeaderRule,
  type QueryMatchType,
  type QueryRule,
} from '../api/endpoints'

type CreateEndpointDrawerProps = {
  onCreated: () => void
  existingEndpoints: Endpoint[]
}

type PriorityPreset = 'high' | 'medium' | 'low' | 'custom'

type FormValues = {
  method: string
  priorityPreset: PriorityPreset
  priorityCustom?: number
  path: string
  contentType: string
  body: string
  queryRules?: Array<{ name?: string; type?: QueryMatchType; value?: string }>
  headerRules?: Array<{ name?: string; type?: HeaderMatchType; value?: string }>
  bodyMode?: BodyMode | ''
  bodyValue?: string
}

type BodyMode =
  | 'JSON_EQUAL'
  | 'JSON_SUBSET'
  | 'JSON_PATH'
  | 'CONTAINS'
  | 'REGEX'
  | 'EMPTY_BODY'

const PRIORITY_PRESET_VALUES: Record<Exclude<PriorityPreset, 'custom'>, number> = {
  high: 1,
  medium: 5,
  low: 9,
}

const QUERY_TYPE_OPTIONS = [
  { value: 'EXACT', label: '精确值' },
  { value: 'REGEX', label: '正则' },
  { value: 'PRESENT', label: '存在' },
  { value: 'ABSENT', label: '不存在' },
]

const HEADER_TYPE_OPTIONS = QUERY_TYPE_OPTIONS

const BODY_MODE_OPTIONS = [
  { value: 'JSON_EQUAL', label: 'JSON 完全相等' },
  { value: 'JSON_SUBSET', label: 'JSON 子集/包含结构' },
  { value: 'JSON_PATH', label: 'JSONPath' },
  { value: 'CONTAINS', label: '包含子串' },
  { value: 'REGEX', label: '正则' },
  { value: 'EMPTY_BODY', label: '匹配空 Body' },
]

function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}

function resolvePriority(values: FormValues): number {
  if (values.priorityPreset === 'custom') {
    return values.priorityCustom ?? 5
  }
  return PRIORITY_PRESET_VALUES[values.priorityPreset ?? 'medium']
}

function withDefaults(values: FormValues): FormValues {
  return {
    ...values,
    method: values.method ?? 'GET',
    contentType: values.contentType ?? 'application/json',
    priorityPreset: values.priorityPreset ?? 'medium',
  }
}

function buildQueryRules(
  rows?: FormValues['queryRules'],
): QueryRule[] | undefined {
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

function buildHeaderRules(
  rows?: FormValues['headerRules'],
): HeaderRule[] | undefined {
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

function buildBodyRule(mode?: BodyMode | '', value?: string): BodyRule | undefined {
  if (!mode) {
    return undefined
  }
  if (mode === 'EMPTY_BODY') {
    return { type: 'JSON_EQUAL', value: null, semanticMode: null }
  }
  const apiType = mode as BodyMatchType
  if (mode === 'JSON_SUBSET') {
    return { type: apiType, value, semanticMode: 'SUBSET' }
  }
  return { type: apiType, value, semanticMode: null }
}

function RuleListFields({
  listName,
  nameLabel,
  helperText,
  emptyText,
}: {
  listName: 'queryRules' | 'headerRules'
  nameLabel: string
  helperText: string
  emptyText: string
}) {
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
                  <Input placeholder={nameLabel} />
                </Form.Item>
                <Form.Item
                  noStyle
                  shouldUpdate={(prev, cur) =>
                    prev[listName]?.[field.name]?.type !== cur[listName]?.[field.name]?.type
                  }
                >
                  {({ getFieldValue }) => {
                    const type = getFieldValue([listName, field.name, 'type']) as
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
                          <Select options={QUERY_TYPE_OPTIONS} />
                        </Form.Item>
                        {needsValueField(type) ? (
                          <Form.Item
                            {...field}
                            name={[field.name, 'value']}
                            label="值"
                            style={{ flex: 1, marginBottom: 0 }}
                          >
                            <Input
                              placeholder={
                                type === 'REGEX' ? '正则表达式' : '期望值'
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
                  onClick={() => remove(field.name)}
                  style={{ marginTop: 30 }}
                />
              </Flex>
            ))}
            <Button type="dashed" block icon={<PlusOutlined />} onClick={() => add()}>
              添加条件
            </Button>
          </>
        )}
      </Form.List>
    </>
  )
}

export function CreateEndpointDrawer({
  onCreated,
  existingEndpoints,
}: CreateEndpointDrawerProps) {
  const { message } = App.useApp()
  const [form] = Form.useForm<FormValues>()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [showCustomPriority, setShowCustomPriority] = useState(false)
  const bodyMode = Form.useWatch('bodyMode', form)

  const submitPayload = async (values: FormValues) => {
    const resolved = withDefaults(values)
    setSubmitting(true)
    try {
      const result = await createEndpoint({
        method: resolved.method,
        path: resolved.path,
        priority:
          showCustomPriority && values.priorityCustom != null
            ? values.priorityCustom
            : resolvePriority(values),
        contentType: resolved.contentType,
        body: values.body,
        queryRules: buildQueryRules(values.queryRules),
        headerRules: buildHeaderRules(values.headerRules),
        bodyRule: buildBodyRule(values.bodyMode, values.bodyValue),
      })
      if (result.ok) {
        setOpen(false)
        form.resetFields()
        setShowCustomPriority(false)
        message.success('接口已创建，已即时生效')
        if (result.duplicateWarning) {
          message.warning(
            '已存在相同方法与路径的接口，请确认优先级与匹配条件是否正确',
          )
        }
        onCreated()
        return
      }
      if (result.status === 400) {
        message.error('路径格式无效，请检查花括号或正则语法')
        return
      }
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  const handleFinish = async (values: FormValues) => {
    const resolved = withDefaults(values)
    const duplicate = existingEndpoints.some(
      (e) => e.method === resolved.method && e.path === resolved.path,
    )
    if (duplicate) {
      Modal.confirm({
        title: '存在相同方法与路径',
        content: `${values.method} ${values.path}`,
        okText: '继续保存',
        cancelText: '返回修改',
        onOk: () => submitPayload(values),
      })
      return
    }
    await submitPayload(values)
  }

  const pathTab = (
    <>
      <Form.Item
        name="method"
        label="方法"
        rules={[{ required: true, message: '请选择 HTTP 方法' }]}
      >
        <Select
          options={['GET', 'POST', 'PUT', 'DELETE', 'PATCH', 'ANY'].map((m) => ({
            value: m,
            label: m,
          }))}
        />
      </Form.Item>
      <Form.Item label="优先级" required>
        <Flex vertical gap={8}>
          <Form.Item name="priorityPreset" noStyle initialValue="medium">
            <Segmented
              options={[
                { label: '高', value: 'high' },
                { label: '中', value: 'medium' },
                { label: '低', value: 'low' },
              ]}
            />
          </Form.Item>
          {!showCustomPriority ? (
            <Button
              type="link"
              style={{ padding: 0, width: 'fit-content' }}
              onClick={() => {
                setShowCustomPriority(true)
                form.setFieldValue('priorityCustom', 5)
              }}
            >
              自定义数字
            </Button>
          ) : (
            <Form.Item
              name="priorityCustom"
              label="精确优先级（1–99，越小越优先）"
              rules={[
                { required: true, message: '请输入优先级' },
                { type: 'number', min: 1, max: 99, message: '优先级需在 1–99 之间' },
              ]}
            >
              <InputNumber min={1} max={99} style={{ width: '100%' }} />
            </Form.Item>
          )}
        </Flex>
      </Form.Item>
      <Form.Item
        name="path"
        label="路径"
        rules={[
          { required: true, message: '请输入路径' },
          { pattern: /^\//, message: '路径需以 / 开头' },
        ]}
      >
        <Input placeholder="/users" />
      </Form.Item>
      <Typography.Text type="secondary" style={{ display: 'block', marginTop: -12, marginBottom: 16 }}>
        示例：精确路径 /users · 路径参数 /users/&#123;id&#125; · 通配 /api/** · 正则 /users/\d+
      </Typography.Text>
      <Form.Item
        name="contentType"
        label="Content-Type"
        rules={[
          { required: true, message: '请输入 Content-Type' },
          {
            pattern: /^[\w.+-]+\/[\w.+-]+$/,
            message: 'Content-Type 格式无效（应为 type/subtype）',
          },
        ]}
      >
        <Input placeholder="application/json" />
      </Form.Item>
      <Form.Item
        name="body"
        label="响应体"
        rules={[{ required: true, message: '请输入响应体' }]}
      >
        <Input.TextArea rows={6} placeholder='{"ok": true}' />
      </Form.Item>
    </>
  )

  const bodyTab = (
    <>
      <Typography.Paragraph type="secondary">
        未配置 Body 条件时不按 Body 过滤；multipart 请求不支持 Body 匹配
      </Typography.Paragraph>
      <Form.Item name="bodyMode" label="匹配方式">
        <Select allowClear placeholder="不配置 Body 条件" options={BODY_MODE_OPTIONS} />
      </Form.Item>
      {bodyMode === 'JSON_EQUAL' || bodyMode === 'JSON_SUBSET' ? (
        <>
          {bodyMode === 'JSON_SUBSET' ? (
            <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 8 }}>
              请求 JSON 包含以下结构即命中（忽略 key 顺序）
            </Typography.Text>
          ) : null}
          <Form.Item name="bodyValue" label="期望 JSON" rules={[{ required: true, message: '请输入期望 JSON' }]}>
            <Input.TextArea rows={4} placeholder='{"status":"ok"}' />
          </Form.Item>
        </>
      ) : null}
      {bodyMode === 'JSON_PATH' ? (
        <Form.Item
          name="bodyValue"
          label="JSONPath 表达式"
          rules={[{ required: true, message: '请输入 JSONPath 表达式' }]}
        >
          <Input placeholder="$.data.id" />
        </Form.Item>
      ) : null}
      {bodyMode === 'CONTAINS' ? (
        <Form.Item name="bodyValue" label="包含子串" rules={[{ required: true, message: '请输入要匹配的文本' }]}>
          <Input placeholder="要匹配的文本" />
        </Form.Item>
      ) : null}
      {bodyMode === 'REGEX' ? (
        <Form.Item
          name="bodyValue"
          label="正则表达式"
          rules={[
            { required: true, message: '请输入正则表达式' },
            { max: 512, message: '正则表达式不能超过 512 字符' },
          ]}
        >
          <Input placeholder="^error.*" />
        </Form.Item>
      ) : null}
    </>
  )

  const tabItems = [
    { key: 'path', label: '路径', children: pathTab },
    {
      key: 'query',
      label: 'Query',
      children: (
        <RuleListFields
          listName="queryRules"
          nameLabel="参数名"
          helperText="已添加的条件之间为「且」关系；未配置 Query 条件时不按 Query 过滤"
          emptyText="未添加 Query 条件 — 点击「添加条件」"
        />
      ),
    },
    {
      key: 'header',
      label: 'Header',
      children: (
        <RuleListFields
          listName="headerRules"
          nameLabel="Header 名"
          helperText="已添加的条件之间为「且」关系；Header 名匹配不区分大小写"
          emptyText="未添加 Header 条件 — 点击「添加条件」"
        />
      ),
    },
    { key: 'body', label: 'Body', children: bodyTab },
  ]

  return (
    <>
      <Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>
        新建接口
      </Button>
      <Drawer
        open={open}
        title="新建接口"
        size={720}
        destroyOnHidden
        onClose={() => setOpen(false)}
        footer={
          <Flex justify="flex-end" gap={12}>
            <Button onClick={() => setOpen(false)}>取消</Button>
            <Button type="primary" loading={submitting} onClick={() => form.submit()}>
              保存
            </Button>
          </Flex>
        }
      >
        <Form
          form={form}
          layout="vertical"
          clearOnDestroy
          initialValues={{ method: 'GET', contentType: 'application/json', priorityPreset: 'medium' }}
          onFinish={handleFinish}
        >
          <Tabs items={tabItems} />
        </Form>
      </Drawer>
    </>
  )
}
