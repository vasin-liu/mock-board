import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowDownOutlined,
  ArrowUpOutlined,
  CopyOutlined,
  DeleteOutlined,
  PlusOutlined,
} from '@ant-design/icons'
import {
  Alert,
  App,
  AutoComplete,
  Button,
  Card,
  Drawer,
  Flex,
  Form,
  Input,
  InputNumber,
  Radio,
  Select,
  Segmented,
  Switch,
  Tabs,
  Tag,
  Typography,
  theme,
} from 'antd'
import {
  createEndpoint,
  getEndpoint,
  updateEndpoint,
  type Endpoint,
  type EndpointConfig,
  type FaultMode,
  type HeaderMatchType,
  type MalformedPreset,
  type PathType,
  type QueryMatchType,
  type ResponseBranch,
  type ResponseHeader,
  type TimeoutStyle,
} from '../api/endpoints'
import { TryMatchPanel } from './TryMatchPanel'
import {
  bodyRuleToForm,
  buildBodyRule,
  buildHeaderRules,
  buildQueryRules,
  MatchingRuleFields,
  type BodyMode,
  type BodyTier,
} from './MatchingRuleFields'
import { ResponseBodyEditor } from './ResponseBodyEditor'
import { ScriptApiCheatSheet } from './ScriptApiCheatSheet'
import { TemplateHelperCheatSheet } from './TemplateHelperCheatSheet'
import type { ResponseBodyMode } from '../api/endpoints'

export type EndpointDrawerProps = {
  mode: 'create' | 'edit'
  open: boolean
  initialData?: Endpoint
  existingEndpoints?: Endpoint[]
  onSaved: () => void
  onClose: () => void
}

type PriorityPreset = 'high' | 'medium' | 'low' | 'custom'

type BranchFormValues = {
  id: string
  name?: string
  enabled: boolean
  description?: string
  isDefault: boolean
  statusCode: number
  contentType: string
  body?: string
  headers?: Array<{ name?: string; value?: string }>
  queryRules?: Array<{ name?: string; type?: QueryMatchType; value?: string }>
  headerRules?: Array<{ name?: string; type?: HeaderMatchType; value?: string }>
  bodyTier?: BodyTier
  bodyMode?: BodyMode | ''
  bodyValue?: string
  bodyAssertGroups?: Array<
    Array<{ path?: string; op?: import('../api/endpoints').JsonAssertOp; value?: string }>
  >
  multipartFields?: Array<{
    name?: string
    op?: import('../api/endpoints').MultipartFieldOp
    value?: string
  }>
  responseBodyMode?: ResponseBodyMode
  delayMs?: number | null
  faultMode?: FaultMode | null
  timeoutStyle?: TimeoutStyle | null
  malformedPreset?: MalformedPreset | null
}

type FormValues = {
  method: string
  path: string
  priorityPreset: PriorityPreset
  priorityCustom?: number
  description?: string
  enabled: boolean
  responses: BranchFormValues[]
}

const PRIORITY_PRESET_VALUES: Record<Exclude<PriorityPreset, 'custom'>, number> = {
  high: 1,
  medium: 5,
  low: 9,
}

const STATUS_PRESETS = [200, 201, 400, 401, 404, 500]

const DELAY_PRESETS = [500, 1000, 3000]

const FAULT_MODE_OPTIONS: Array<{ value: FaultMode | ''; label: string }> = [
  { value: '', label: '无' },
  { value: 'timeout', label: '超时' },
  { value: 'connection_reset', label: '连接重置' },
  { value: 'malformed', label: '畸形' },
]

const MALFORMED_PRESET_OPTIONS: Array<{ value: MalformedPreset; label: string }> = [
  { value: 'truncated_body', label: '截断 Body' },
  { value: 'wrong_content_length', label: '错误 Content-Length' },
  { value: 'invalid_json', label: '无效 JSON' },
]

const FAULT_ALERT_MESSAGE =
  '当前已启用扩展故障：保存后 Mock 面不会写出「响应」页签中的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。'

const FAULT_RESPONSE_REMINDER =
  '当前已启用扩展故障：Mock 面不会写出本页签的状态码、Header 与 Body（字段仍可编辑；请到「故障」页签清除后生效）。'

const FAULT_TAG_LABEL: Record<FaultMode, string> = {
  timeout: '超时',
  connection_reset: '连接重置',
  malformed: '畸形',
}

const FAULT_TAG_COLOR: Record<FaultMode, string> = {
  timeout: 'magenta',
  connection_reset: 'red',
  malformed: 'purple',
}

function faultHelpText(
  faultMode?: FaultMode | null,
  timeoutStyle?: TimeoutStyle | null,
  malformedPreset?: MalformedPreset | null,
): string {
  if (!faultMode) {
    return '不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。'
  }
  if (faultMode === 'timeout') {
    if (timeoutStyle === 'gateway') {
      return '等待「响应延迟」后返回 HTTP 504 与 {"error":"gateway timeout"}。须配置延迟。'
    }
    if (timeoutStyle === 'close') {
      return '等待「响应延迟」后关闭已建立的连接，不返回完整 HTTP 响应。须配置延迟。'
    }
    return '请选择超时方式：断连（关闭连接）或网关 504。须配置延迟。'
  }
  if (faultMode === 'connection_reset') {
    return '尽快（可叠加延迟）以 TCP RST 断开；客户端通常看到 Connection reset。与「超时 → 断连」不同：RST 为连接重置，断连为延迟后正常关闭。'
  }
  if (malformedPreset === 'truncated_body') {
    return '固定 HTTP 200：按已保存 Body 原文截断写出（不渲染模板/脚本）。可叠加延迟。'
  }
  if (malformedPreset === 'wrong_content_length') {
    return '固定 HTTP 200：Body 完整写出，但 Content-Length 故意偏大。可叠加延迟。'
  }
  if (malformedPreset === 'invalid_json') {
    return '固定 HTTP 200：破坏已保存 Body 首字符，Content-Type 为 JSON。可叠加延迟。'
  }
  return '请选择畸形预设。固定返回 200，原材料为已保存 Body 原文（不渲染模板/脚本）。'
}

const PATH_TYPE_LABELS: Record<PathType, string> = {
  EXACT: '精确',
  PARAM: '路径参数',
  WILDCARD: '通配',
  REGEX: '正则',
}

const PATH_TYPE_COLORS: Record<PathType, string> = {
  EXACT: 'blue',
  PARAM: 'cyan',
  WILDCARD: 'orange',
  REGEX: 'geekblue',
}

const CONTENT_TYPE_OPTIONS = [
  { value: 'application/json', label: 'application/json' },
  { value: 'application/xml', label: 'application/xml' },
  { value: 'text/plain', label: 'text/plain' },
  { value: 'text/html', label: 'text/html' },
  { value: 'text/xml', label: 'text/xml' },
  { value: 'application/octet-stream', label: 'application/octet-stream' },
]

function resolvePriority(values: FormValues, showCustomPriority: boolean): number {
  if (showCustomPriority && values.priorityCustom != null) {
    return values.priorityCustom
  }
  if (values.priorityPreset === 'custom') {
    return values.priorityCustom ?? 5
  }
  return PRIORITY_PRESET_VALUES[values.priorityPreset ?? 'medium']
}

function priorityToPreset(priority: number): { preset: PriorityPreset; custom?: number } {
  const entry = Object.entries(PRIORITY_PRESET_VALUES).find(([, v]) => v === priority)
  if (entry) {
    return { preset: entry[0] as PriorityPreset }
  }
  return { preset: 'custom', custom: priority }
}

function statusTagColor(status: number): string {
  if (status >= 500) return 'red'
  if (status >= 400) return 'orange'
  if (status >= 300) return 'cyan'
  return 'green'
}

function createDefaultBranch(): BranchFormValues {
  return {
    id: crypto.randomUUID(),
    enabled: true,
    isDefault: true,
    statusCode: 200,
    contentType: 'application/json',
    body: '',
    headers: [],
    queryRules: [],
    headerRules: [],
    bodyTier: '',
    bodyMode: '',
    bodyAssertGroups: [],
    multipartFields: [],
    responseBodyMode: 'static',
  }
}

function buildResponseHeaders(
  rows?: Array<{ name?: string; value?: string }>,
): ResponseHeader[] | undefined {
  if (!rows?.length) {
    return undefined
  }
  const headers = rows
    .filter((row) => row.name?.trim())
    .map((row) => ({
      name: row.name!.trim(),
      value: row.value ?? '',
    }))
  return headers.length > 0 ? headers : undefined
}

function hasDuplicateHeaders(rows?: Array<{ name?: string; value?: string }>): boolean {
  if (!rows?.length) return false
  const seen = new Set<string>()
  for (const row of rows) {
    const name = row.name?.trim()
    if (!name) continue
    const key = `${name.toLowerCase()}\0${row.value ?? ''}`
    if (seen.has(key)) return true
    seen.add(key)
  }
  return false
}

function branchToForm(branch: ResponseBranch): BranchFormValues {
  const bodyForm = bodyRuleToForm(branch.bodyRule)
  return {
    id: branch.id,
    name: branch.name,
    enabled: branch.enabled,
    description: branch.description,
    isDefault: branch.isDefault,
    statusCode: branch.statusCode ?? 200,
    contentType: branch.contentType ?? 'application/json',
    body: branch.body ?? '',
    headers: branch.headers?.map((h) => ({ name: h.name, value: h.value })) ?? [],
    queryRules: branch.queryRules?.map((r) => ({ ...r })) ?? [],
    headerRules: branch.headerRules?.map((r) => ({ ...r })) ?? [],
    bodyTier: bodyForm.bodyTier,
    bodyMode: bodyForm.bodyMode,
    bodyValue: bodyForm.bodyValue,
    bodyAssertGroups: bodyForm.bodyAssertGroups ?? [],
    multipartFields: bodyForm.multipartFields ?? [],
    responseBodyMode: branch.bodyMode ?? 'static',
    delayMs: branch.delayMs ?? undefined,
    faultMode: branch.faultMode ?? undefined,
    timeoutStyle: branch.timeoutStyle ?? undefined,
    malformedPreset: branch.malformedPreset ?? undefined,
  }
}

function endpointToFormValues(endpoint: Endpoint): FormValues {
  const { preset, custom } = priorityToPreset(endpoint.priority)
  const responses =
    endpoint.config.responses?.length
      ? endpoint.config.responses.map(branchToForm)
      : [createDefaultBranch()]

  return {
    method: endpoint.method,
    path: endpoint.path,
    priorityPreset: preset,
    priorityCustom: custom,
    description: endpoint.config.description,
    enabled: endpoint.enabled,
    responses,
  }
}

function buildBranchPayload(branch: BranchFormValues): ResponseBranch {
  const payload: ResponseBranch = {
    id: branch.id,
    name: branch.name?.trim() || undefined,
    enabled: branch.enabled,
    description: branch.description?.trim() || undefined,
    isDefault: branch.isDefault,
    queryRules: buildQueryRules(branch.queryRules),
    headerRules: buildHeaderRules(branch.headerRules),
    bodyRule: buildBodyRule(
      branch.bodyTier,
      branch.bodyMode,
      branch.bodyValue,
      branch.bodyAssertGroups,
      branch.multipartFields,
    ),
    statusCode: branch.statusCode,
    contentType: branch.contentType,
    headers: buildResponseHeaders(branch.headers),
    bodyMode: branch.responseBodyMode ?? 'static',
    body: branch.body ?? '',
  }
  if (branch.delayMs != null) {
    payload.delayMs = branch.delayMs
  }
  if (branch.faultMode) {
    payload.faultMode = branch.faultMode
    if (branch.faultMode === 'timeout' && branch.timeoutStyle) {
      payload.timeoutStyle = branch.timeoutStyle
    }
    if (branch.faultMode === 'malformed' && branch.malformedPreset) {
      payload.malformedPreset = branch.malformedPreset
    }
  }
  return payload
}

function buildConfig(values: FormValues): EndpointConfig {
  return {
    description: values.description?.trim() || undefined,
    responses: values.responses.map(buildBranchPayload),
  }
}

function createInitialValues(): FormValues {
  return {
    method: 'GET',
    path: '',
    priorityPreset: 'medium',
    enabled: true,
    responses: [createDefaultBranch()],
  }
}

export function EndpointDrawer({
  mode,
  open,
  initialData,
  existingEndpoints = [],
  onSaved,
  onClose,
}: EndpointDrawerProps) {
  const { message, modal } = App.useApp()
  const { token } = theme.useToken()
  const [form] = Form.useForm<FormValues>()
  const [submitting, setSubmitting] = useState(false)
  const [showCustomPriority, setShowCustomPriority] = useState(false)
  const [selectedBranchIndex, setSelectedBranchIndex] = useState(0)
  const [studioTab, setStudioTab] = useState('matching')
  const [conflictVisible, setConflictVisible] = useState(false)
  const [loadedVersion, setLoadedVersion] = useState<number | undefined>(initialData?.version)
  const [loadingEdit, setLoadingEdit] = useState(false)
  const [pathTypeHint, setPathTypeHint] = useState<PathType | null>(null)
  const [formKey, setFormKey] = useState('create')
  const [isStacked, setIsStacked] = useState(() =>
    typeof window !== 'undefined' ? window.innerWidth < 768 : false,
  )

  const formDirtyRef = useRef(false)
  const [formDirty, setFormDirtyState] = useState(false)
  const setFormDirty = (dirty: boolean) => {
    formDirtyRef.current = dirty
    setFormDirtyState(dirty)
  }
  const [responsesState, setResponsesState] = useState<BranchFormValues[]>(() =>
    createInitialValues().responses,
  )

  const watchedResponses = Form.useWatch('responses', form) as BranchFormValues[] | undefined
  const watchedMethod = Form.useWatch('method', form) as string | undefined
  const watchedPath = Form.useWatch('path', form) as string | undefined
  const branchList =
    (watchedResponses?.length ?? 0) >= responsesState.length
      ? (watchedResponses ?? responsesState)
      : responsesState

  const currentResponses = useCallback((): BranchFormValues[] => {
    const formResponses = form.getFieldValue('responses') as BranchFormValues[] | undefined
    return formResponses?.length ? formResponses : responsesState
  }, [form, responsesState])

  /** Draft-first try-match payload from unsaved Form (D-04 / D-10). Never scope=live. */
  const getDraftConfig = useCallback(() => {
    const values = form.getFieldsValue(true) as FormValues
    const responses = currentResponses()
    const merged: FormValues = { ...values, responses }
    if (!merged.method?.trim() || !merged.path?.trim()) {
      return null
    }
    return {
      method: merged.method,
      path: merged.path,
      priority: resolvePriority(merged, showCustomPriority),
      config: buildConfig(merged),
    }
  }, [form, currentResponses, showCustomPriority])

  useEffect(() => {
    const mq = window.matchMedia('(max-width: 767px)')
    const handler = () => setIsStacked(mq.matches)
    handler()
    mq.addEventListener('change', handler)
    return () => mq.removeEventListener('change', handler)
  }, [])

  const prevBranchIndexRef = useRef(selectedBranchIndex)
  useEffect(() => {
    if (prevBranchIndexRef.current === selectedBranchIndex) {
      return
    }
    prevBranchIndexRef.current = selectedBranchIndex
    setStudioTab('matching')
  }, [selectedBranchIndex])

  useEffect(() => {
    if (!open) {
      return
    }
    let cancelled = false

    const applyCreate = () => {
      const values = createInitialValues()
      setFormKey('create')
      setPathTypeHint(null)
      form.resetFields()
      form.setFieldsValue(values)
      setResponsesState(values.responses)
      setShowCustomPriority(false)
      setSelectedBranchIndex(0)
      setConflictVisible(false)
      setFormDirty(false)
    }

    const applyEdit = async () => {
      if (!initialData?.id) {
        return
      }
      setLoadingEdit(true)
      try {
        const fresh = await getEndpoint(initialData.id)
        if (cancelled) {
          return
        }
        const values = endpointToFormValues(fresh)
        setFormKey(`edit-${fresh.id}`)
        setPathTypeHint(fresh.pathType)
        form.resetFields()
        form.setFieldsValue(values)
        setResponsesState(values.responses)
        setShowCustomPriority(values.priorityPreset === 'custom')
        setLoadedVersion(fresh.version)
        setSelectedBranchIndex(0)
        setConflictVisible(false)
        setFormDirty(false)
      } catch {
        if (!cancelled) {
          message.error('加载接口详情失败')
        }
      } finally {
        if (!cancelled) {
          setLoadingEdit(false)
        }
      }
    }

    if (mode === 'edit' && initialData?.id) {
      void applyEdit()
    } else if (mode === 'create') {
      applyCreate()
    }

    return () => {
      cancelled = true
    }
  }, [open, mode, initialData?.id, form, message])

  const drawerTitle = useMemo(() => {
    if (mode === 'create') {
      return '新建接口'
    }
    const method = initialData?.method ?? form.getFieldValue('method') ?? ''
    const path = initialData?.path ?? form.getFieldValue('path') ?? ''
    return `编辑接口 — ${method} ${path}`
  }, [mode, initialData, form, open])

  const handleClose = useCallback(() => {
    const initialBranchCount =
      mode === 'edit' && initialData
        ? (initialData.config.responses?.length ?? 1)
        : 1
    const dirty =
      formDirtyRef.current ||
      form.isFieldsTouched(true) ||
      responsesState.length !== initialBranchCount

    if (dirty) {
      modal.confirm({
        title: '放弃未保存的更改？',
        content: '关闭后将丢失未保存的修改。',
        okText: '放弃更改',
        cancelText: '继续编辑',
        onOk: () => {
          form.resetFields()
          onClose()
        },
      })
      return
    }
    onClose()
  }, [form, initialData, mode, modal, onClose, responsesState])

  const submitPayload = async (values: FormValues) => {
    const responses = values.responses ?? []
    for (const branch of responses) {
      if (hasDuplicateHeaders(branch.headers)) {
        message.error('存在完全相同的 Header 行')
        return
      }
      if (branch.bodyTier === 'path_assert') {
        const hasValidAssert = (branch.bodyAssertGroups ?? []).some((group) =>
          group.some((row) => row.path?.trim()),
        )
        if (!hasValidAssert) {
          message.error('路径断言模式下至少添加一条有效断言（路径不能为空）')
          return
        }
      }
      if (branch.bodyTier === 'multipart') {
        const hasValidField = (branch.multipartFields ?? []).some((row) =>
          row.name?.trim(),
        )
        if (!hasValidField) {
          message.error(
            'Multipart 字段模式下至少添加一条有效字段规则（字段名不能为空）',
          )
          return
        }
      }
      if (branch.statusCode === 204 && branch.body?.trim()) {
        message.warning('状态码 204 通常不包含响应体')
      }
    }

    const config = buildConfig(values)
    const payload = {
      method: values.method,
      path: values.path,
      priority: resolvePriority(values, showCustomPriority),
      enabled: values.enabled,
      config,
    }

    setSubmitting(true)
    try {
      if (mode === 'create') {
        const result = await createEndpoint(payload)
        if (result.ok) {
          message.success('接口已创建，已即时生效')
          if (result.duplicateWarning) {
            message.warning(
              '已存在相同方法与路径的接口，请确认优先级与匹配条件是否正确',
            )
          }
          form.resetFields()
          onSaved()
          onClose()
          return
        }
        if (result.status === 400) {
          if (result.branchId) {
            const kind = applyDynamicSaveError(responses, result.branchId)
            message.error(
              kind === 'script'
                ? '无法保存：存在脚本错误'
                : '无法保存：存在模板语法错误',
            )
            return
          }
          message.error(result.detail ?? '请检查表单中的接口与分支配置')
          return
        }
        message.error('保存失败，请稍后重试')
        return
      }

      if (!initialData?.id) {
        message.error('保存失败，请稍后重试')
        return
      }

      const result = await updateEndpoint(initialData.id, {
        ...payload,
        version: loadedVersion ?? initialData.version ?? 0,
      })

      if (result.ok) {
        message.success('接口已保存，已即时生效')
        form.resetFields()
        onSaved()
        onClose()
        return
      }
      if (result.conflict) {
        setConflictVisible(true)
        return
      }
      if (result.status === 400) {
        if (result.branchId) {
          const kind = applyDynamicSaveError(responses, result.branchId)
          message.error(
            kind === 'script'
              ? '无法保存：存在脚本错误'
              : '无法保存：存在模板语法错误',
          )
          return
        }
        message.error(result.detail ?? '请检查表单中的接口与分支配置')
        return
      }
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  const handleFinish = async (values: FormValues) => {
    const responses = currentResponses()
    const merged: FormValues = { ...values, responses }

    const excludeId = mode === 'edit' ? initialData?.id : undefined
    const duplicate = existingEndpoints.some(
      (e) => e.id !== excludeId && e.method === merged.method && e.path === merged.path,
    )
    if (duplicate) {
      modal.confirm({
        title: '存在相同方法与路径',
        content: `${merged.method} ${merged.path}`,
        okText: '继续保存',
        cancelText: '返回修改',
        onOk: () => submitPayload(merged),
      })
      return
    }
    await submitPayload(merged)
  }

  const handleReload = async () => {
    if (!initialData?.id) return
    try {
      const fresh = await getEndpoint(initialData.id)
      const values = endpointToFormValues(fresh)
      form.setFieldsValue(values)
      setResponsesState(values.responses)
      setPathTypeHint(fresh.pathType)
      setLoadedVersion(fresh.version)
      setConflictVisible(false)
      message.success('已重新加载')
    } catch {
      message.error('重新加载失败，请稍后重试')
    }
  }

  const handleAddBranch = () => {
    const current = currentResponses()
    const newBranch: BranchFormValues = {
      ...createDefaultBranch(),
      isDefault: false,
    }
    const next = [...current, newBranch]
    form.setFieldValue('responses', next)
    setResponsesState(next)
    setFormDirty(true)
    setSelectedBranchIndex(current.length)
  }

  const handleCopyBranch = (index: number) => {
    const current = currentResponses()
    const source = current[index]
    const copy: BranchFormValues = {
      ...structuredClone(source),
      id: crypto.randomUUID(),
      isDefault: false,
      name: source.name ? `${source.name} 副本` : undefined,
    }
    const next = [...current]
    next.splice(index + 1, 0, copy)
    form.setFieldValue('responses', next)
    setResponsesState(next)
    setSelectedBranchIndex(index + 1)
  }

  const handleDeleteBranch = (index: number) => {
    const current = currentResponses()
    if (current.length <= 1) {
      message.warning('至少保留一个响应分支')
      return
    }
    const branch = current[index]
    const remove = () => {
      const next = current.filter((_, i) => i !== index)
      if (branch.isDefault && next.length > 0) {
        next[0] = { ...next[0], isDefault: true }
      }
      form.setFieldValue('responses', next)
      setResponsesState(next)
      setSelectedBranchIndex(Math.min(selectedBranchIndex, Math.max(0, index - 1)))
    }
    if (branch.name?.trim()) {
      modal.confirm({
        title: `删除分支「${branch.name.trim()}」？`,
        content: '删除后无法恢复。',
        okText: '删除',
        okButtonProps: { danger: true },
        cancelText: '取消',
        onOk: remove,
      })
      return
    }
    remove()
  }

  const handleMoveBranch = (index: number, direction: -1 | 1) => {
    const target = index + direction
    const current = currentResponses()
    if (target < 0 || target >= current.length) return
    const next = [...current]
    ;[next[index], next[target]] = [next[target], next[index]]
    form.setFieldValue('responses', next)
    setResponsesState(next)
    setSelectedBranchIndex(target)
  }

  const handleSetDefault = (index: number) => {
    const current = currentResponses()
    const next = current.map((b, i) => ({ ...b, isDefault: i === index }))
    form.setFieldValue('responses', next)
    setResponsesState(next)
  }

  const applyDynamicSaveError = (
    responses: BranchFormValues[],
    branchId?: string,
  ): 'script' | 'template' => {
    if (!branchId) return 'template'
    const index = responses.findIndex((b) => b.id === branchId)
    if (index < 0) return 'template'
    setSelectedBranchIndex(index)
    const branch = responses[index]
    const branchName = branch.name?.trim() || `分支 ${index + 1}`
    const isScript = branch.responseBodyMode === 'script'
    form.setFields([
      {
        name: ['responses', index, 'body'],
        errors: [
          isScript
            ? `分支「${branchName}」脚本错误`
            : `分支「${branchName}」模板语法错误`,
        ],
      },
    ])
    return isScript ? 'script' : 'template'
  }

  return (
    <Drawer
      open={open}
      title={drawerTitle}
      width={960}
      destroyOnHidden
      onClose={handleClose}
      footer={
        <Flex justify="flex-end" gap={12}>
          <Button onClick={handleClose}>取消</Button>
          <Button type="primary" loading={submitting || loadingEdit} onClick={() => form.submit()}>
            保存
          </Button>
        </Flex>
      }
    >
      {conflictVisible ? (
        <Alert
          type="error"
          showIcon
          style={{ marginBottom: 16 }}
          message="配置已被他人修改，请重新加载后再保存"
          action={
            <Button size="small" onClick={() => void handleReload()}>
              重新加载
            </Button>
          }
        />
      ) : null}

      {loadingEdit ? (
        <Alert type="info" showIcon message="正在加载接口详情…" style={{ marginBottom: 16 }} />
      ) : null}

      <Form
        key={formKey}
        form={form}
        layout="vertical"
        preserve
        initialValues={createInitialValues()}
        onValuesChange={() => setFormDirty(true)}
        onFinish={handleFinish}
      >
        <div
          data-testid="endpoint-identity-strip"
          style={{
            position: 'sticky',
            top: 0,
            zIndex: 1,
            background: token.colorBgContainer,
            borderBottom: `1px solid ${token.colorBorderSecondary}`,
            padding: '8px 0',
            marginBottom: 16,
          }}
        >
          <Flex gap={16} wrap="wrap" align="flex-start">
            <Form.Item
              name="method"
              label="方法"
              rules={[{ required: true, message: '请选择 HTTP 方法' }]}
              style={{ minWidth: 120, flex: '0 0 120px', marginBottom: 0 }}
            >
              <Select
                options={['GET', 'POST', 'PUT', 'DELETE', 'PATCH', 'ANY'].map((m) => ({
                  value: m,
                  label: m,
                }))}
              />
            </Form.Item>
            <Form.Item
              name="path"
              label="路径"
              rules={[
                { required: true, message: '请输入路径' },
                { pattern: /^\//, message: '路径需以 / 开头' },
              ]}
              style={{ flex: 1, minWidth: 200, marginBottom: 0 }}
            >
              <Input placeholder="/users 或 /users/{id}" />
            </Form.Item>
            {pathTypeHint ? (
              <Form.Item label="路径类型" style={{ marginBottom: 0 }}>
                <Tag color={PATH_TYPE_COLORS[pathTypeHint]}>{PATH_TYPE_LABELS[pathTypeHint]}</Tag>
              </Form.Item>
            ) : null}
          </Flex>
        </div>

        <Typography.Title level={5} style={{ marginTop: 0 }}>
          接口信息
        </Typography.Title>
        <Flex gap={16} wrap="wrap">
          <Form.Item name="enabled" label="启用" valuePropName="checked">
            <Switch aria-label="启用接口" />
          </Form.Item>
        </Flex>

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
                  form.setFieldValue('priorityPreset', 'custom')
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

        <Form.Item name="description" label="描述">
          <Input placeholder="可选，便于团队识别此接口用途" />
        </Form.Item>

        <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 16 }}>
          示例：精确路径 /users · 路径参数 /users/&#123;id&#125; · 通配 /api/** · 正则 /users/\d+
        </Typography.Text>

        <Flex
          gap={16}
          style={{
            flexDirection: isStacked ? 'column' : 'row',
            alignItems: 'stretch',
          }}
        >
          <div
            style={{
              width: isStacked ? '100%' : 240,
              flexShrink: 0,
              maxHeight: isStacked ? 200 : undefined,
              overflowY: isStacked ? 'auto' : undefined,
            }}
          >
            <Typography.Title level={5}>响应分支</Typography.Title>
            <div role="listbox" aria-label="响应分支列表">
              {branchList.map((branch, index) => {
                if (!branch) return null
                const displayName = branch.name?.trim() || `分支 ${index + 1}`
                const isActive = index === selectedBranchIndex
                return (
                  <div
                    key={branch.id}
                    role="option"
                    aria-selected={isActive}
                    onClick={() => setSelectedBranchIndex(index)}
                    style={{
                      padding: '8px 12px',
                      marginBottom: 4,
                      cursor: 'pointer',
                      borderLeft: isActive ? '2px solid #1677ff' : '2px solid transparent',
                      opacity: branch.enabled ? 1 : 0.45,
                      background: isActive ? '#f0f5ff' : 'transparent',
                      borderRadius: 4,
                    }}
                  >
                    <Flex justify="space-between" align="center">
                      <Typography.Text strong>{displayName}</Typography.Text>
                      <Flex gap={4}>
                        <Tag color={statusTagColor(branch.statusCode ?? 200)}>
                          {branch.statusCode ?? 200}
                        </Tag>
                        {branch.responseBodyMode === 'template' ? (
                          <Tag color="geekblue">模板</Tag>
                        ) : null}
                        {branch.responseBodyMode === 'script' ? (
                          <Tag color="orange">脚本</Tag>
                        ) : null}
                        {branch.isDefault ? <Tag color="gold">默认</Tag> : null}
                        {branch.faultMode ? (
                          <Tag color={FAULT_TAG_COLOR[branch.faultMode]}>
                            {FAULT_TAG_LABEL[branch.faultMode]}
                          </Tag>
                        ) : null}
                        {branch.delayMs != null ? (
                          <Tag color="orange">延迟 {branch.delayMs}ms</Tag>
                        ) : null}
                      </Flex>
                    </Flex>
                  </div>
                )
              })}
            </div>
            <Button
              type="dashed"
              block
              icon={<PlusOutlined />}
              style={{ marginTop: 8 }}
              onClick={handleAddBranch}
            >
              + 添加分支
            </Button>
          </div>

          <div style={{ flex: 1, minWidth: 0 }}>
            {branchList.map((branch, branchIndex) => {
              if (!branch) return null
              const branchBodyMode =
                watchedResponses?.[branchIndex]?.responseBodyMode ??
                branch.responseBodyMode ??
                'static'
              const isVisible = branchIndex === selectedBranchIndex
              return (
              <div key={branch.id} style={{ display: isVisible ? 'block' : 'none' }} aria-hidden={!isVisible}>
              <Card size="small" style={{ padding: 0 }}>
                <Flex justify="space-between" align="center" wrap="wrap" gap={8} style={{ marginBottom: 16 }}>
                  <Form.Item
                    name={['responses', branchIndex, 'name']}
                    label="分支名称"
                    style={{ flex: 1, marginBottom: 0, minWidth: 160 }}
                  >
                    <Input placeholder={`分支 ${branchIndex + 1}`} />
                  </Form.Item>
                  <Form.Item
                    name={['responses', branchIndex, 'enabled']}
                    label="启用"
                    valuePropName="checked"
                    style={{ marginBottom: 0 }}
                  >
                    <Switch aria-label="启用分支" />
                  </Form.Item>
                  <Flex gap={4}>
                    <Button
                      type="text"
                      icon={<ArrowUpOutlined />}
                      aria-label="上移分支"
                      disabled={branchIndex === 0}
                      onClick={() => handleMoveBranch(branchIndex, -1)}
                    />
                    <Button
                      type="text"
                      icon={<ArrowDownOutlined />}
                      aria-label="下移分支"
                      disabled={branchIndex >= branchList.length - 1}
                      onClick={() => handleMoveBranch(branchIndex, 1)}
                    />
                    <Button
                      type="text"
                      icon={<CopyOutlined />}
                      aria-label="复制分支"
                      onClick={() => handleCopyBranch(branchIndex)}
                    />
                    <Button
                      type="text"
                      danger
                      icon={<DeleteOutlined />}
                      aria-label="删除分支"
                      onClick={() => handleDeleteBranch(branchIndex)}
                    />
                  </Flex>
                </Flex>

                <Form.Item name={['responses', branchIndex, 'id']} hidden>
                  <Input />
                </Form.Item>
                <Form.Item name={['responses', branchIndex, 'isDefault']} hidden>
                  <Input />
                </Form.Item>

                <Radio
                  checked={branch.isDefault}
                  onChange={() => handleSetDefault(branchIndex)}
                  style={{ marginBottom: 12 }}
                >
                  设为默认分支
                </Radio>

                <Form.Item
                  name={['responses', branchIndex, 'description']}
                  label="分支描述"
                >
                  <Input placeholder="可选" />
                </Form.Item>

                {(() => {
                  const faultMode =
                    (watchedResponses?.[branchIndex]?.faultMode ?? branch.faultMode) || undefined
                  const timeoutStyle =
                    watchedResponses?.[branchIndex]?.timeoutStyle ?? branch.timeoutStyle
                  const malformedPreset =
                    watchedResponses?.[branchIndex]?.malformedPreset ?? branch.malformedPreset
                  const helpId = `fault-help-${branchIndex}`
                  return (
                <Tabs
                  data-testid="matching-studio-tabs"
                  activeKey={studioTab}
                  onChange={setStudioTab}
                  destroyOnHidden={false}
                  items={[
                    {
                      key: 'matching',
                      label: '匹配',
                      children: (
                        <div style={{ paddingTop: 8 }}>
                          <MatchingRuleFields
                            prefix={['responses', branchIndex]}
                            disabled={branch.isDefault}
                          />
                        </div>
                      ),
                    },
                    {
                      key: 'responses',
                      label: '响应',
                      children: (
                        <div style={{ paddingTop: 8 }}>
                          {faultMode ? (
                            <Typography.Text
                              type="secondary"
                              style={{ display: 'block', marginBottom: 12 }}
                            >
                              {FAULT_RESPONSE_REMINDER}
                            </Typography.Text>
                          ) : null}
                          <Form.Item
                            name={['responses', branchIndex, 'statusCode']}
                            label="状态码"
                            rules={[
                              { required: true, message: '请输入状态码' },
                              {
                                type: 'number',
                                min: 100,
                                max: 599,
                                message: '状态码需在 100–599 之间',
                              },
                            ]}
                          >
                            <InputNumber
                              min={100}
                              max={599}
                              placeholder="200"
                              style={{ width: 120 }}
                            />
                          </Form.Item>
                          <Flex gap={8} wrap="wrap" style={{ marginTop: -12, marginBottom: 16 }}>
                            {STATUS_PRESETS.map((code) => (
                              <Button
                                key={code}
                                size="small"
                                onClick={() =>
                                  form.setFieldValue(
                                    ['responses', branchIndex, 'statusCode'],
                                    code,
                                  )
                                }
                              >
                                {code}
                              </Button>
                            ))}
                          </Flex>
                          <Form.Item
                            name={['responses', branchIndex, 'contentType']}
                            label="Content-Type"
                            rules={[
                              { required: true, message: '请选择或输入 Content-Type' },
                              {
                                pattern: /^[\w.+-]+\/[\w.+-]+(\s*;.*)?$/,
                                message: 'Content-Type 格式无效（应为 type/subtype）',
                              },
                            ]}
                          >
                            <AutoComplete
                              options={CONTENT_TYPE_OPTIONS}
                              placeholder="application/json"
                              filterOption={(input, option) =>
                                String(option?.value ?? '')
                                  .toLowerCase()
                                  .includes(input.toLowerCase())
                              }
                              style={{ width: '100%' }}
                            />
                          </Form.Item>

                          <Typography.Text
                            type="secondary"
                            style={{ display: 'block', marginBottom: 8 }}
                          >
                            可添加多个同名 Header（如 Set-Cookie）；Content-Type 请使用上方字段
                          </Typography.Text>
                          <Form.List name={['responses', branchIndex, 'headers']}>
                            {(fields, { add, remove }) => (
                              <>
                                {fields.map((field) => (
                                  <Flex
                                    key={field.key}
                                    gap={12}
                                    align="start"
                                    style={{ marginBottom: 12 }}
                                  >
                                    <Form.Item
                                      {...field}
                                      name={[field.name, 'name']}
                                      label="Header 名"
                                      rules={[{ required: true, message: 'Header 名不能为空' }]}
                                      style={{ flex: 1, marginBottom: 0 }}
                                    >
                                      <Input placeholder="Header 名" />
                                    </Form.Item>
                                    <Form.Item
                                      {...field}
                                      name={[field.name, 'value']}
                                      label="值"
                                      style={{ flex: 1, marginBottom: 0 }}
                                    >
                                      <Input placeholder="值" />
                                    </Form.Item>
                                    <Button
                                      type="text"
                                      danger
                                      icon={<DeleteOutlined />}
                                      aria-label="删除 Header"
                                      onClick={() => remove(field.name)}
                                      style={{ marginTop: 30 }}
                                    />
                                  </Flex>
                                ))}
                                <Button
                                  type="dashed"
                                  block
                                  icon={<PlusOutlined />}
                                  onClick={() => add()}
                                >
                                  添加 Header
                                </Button>
                              </>
                            )}
                          </Form.List>

                          <Form.Item
                            name={['responses', branchIndex, 'responseBodyMode']}
                            label="响应体类型"
                            style={{ marginTop: 16 }}
                          >
                            <Segmented
                              data-testid="response-body-mode-segmented"
                              aria-label="响应体类型"
                              options={[
                                { label: '静态', value: 'static' },
                                { label: '模板', value: 'template' },
                                { label: '脚本', value: 'script' },
                              ]}
                            />
                          </Form.Item>

                          {branchBodyMode === 'static' ? (
                            <Typography.Text
                              type="secondary"
                              style={{ display: 'block', marginBottom: 8 }}
                            >
                              原样返回文本，不解析 {'{{ }}'}
                            </Typography.Text>
                          ) : null}
                          {branchBodyMode === 'template' ? (
                            <Typography.Text
                              type="secondary"
                              style={{ display: 'block', marginBottom: 8 }}
                            >
                              使用 Handlebars 模板；保存后调用 Mock 面验证渲染结果
                            </Typography.Text>
                          ) : null}
                          {branchBodyMode === 'script' ? (
                            <Typography.Text
                              type="secondary"
                              style={{ display: 'block', marginBottom: 8 }}
                            >
                              使用 JavaScript 编写返回逻辑；须同步 return，保存后调用 Mock 面验证
                            </Typography.Text>
                          ) : null}

                          {branchBodyMode === 'template' ? <TemplateHelperCheatSheet /> : null}
                          {branchBodyMode === 'script' ? <ScriptApiCheatSheet /> : null}

                          <Form.Item name={['responses', branchIndex, 'body']} label="响应体">
                            {branchBodyMode === 'template' || branchBodyMode === 'script' ? (
                              <ResponseBodyEditor
                                language={
                                  branchBodyMode === 'script' ? 'javascript' : 'handlebars'
                                }
                              />
                            ) : (
                              <Input.TextArea rows={6} placeholder='{"ok": true}' />
                            )}
                          </Form.Item>
                        </div>
                      ),
                    },
                    {
                      key: 'faults',
                      label: '故障',
                      children: (
                        <div style={{ paddingTop: 8 }}>
                          <Form.Item
                            name={['responses', branchIndex, 'faultMode']}
                            label="故障类型"
                            getValueFromEvent={(value: FaultMode | '' | null | undefined) =>
                              value || undefined
                            }
                            getValueProps={(value: FaultMode | null | undefined) => ({
                              value: value ?? '',
                            })}
                            style={{ marginBottom: 8 }}
                          >
                            <Select
                              aria-label="故障类型"
                              aria-describedby={helpId}
                              options={FAULT_MODE_OPTIONS}
                              style={{ width: '100%' }}
                              onChange={(value: FaultMode | '') => {
                                const mode = value || undefined
                                const prefix = ['responses', branchIndex] as const
                                form.setFieldValue([...prefix, 'faultMode'], mode)
                                if (!mode) {
                                  form.setFieldValue([...prefix, 'timeoutStyle'], undefined)
                                  form.setFieldValue([...prefix, 'malformedPreset'], undefined)
                                } else if (mode === 'timeout') {
                                  const currentStyle = form.getFieldValue([
                                    ...prefix,
                                    'timeoutStyle',
                                  ]) as TimeoutStyle | undefined
                                  form.setFieldValue(
                                    [...prefix, 'timeoutStyle'],
                                    currentStyle ?? 'close',
                                  )
                                  form.setFieldValue([...prefix, 'malformedPreset'], undefined)
                                } else if (mode === 'connection_reset') {
                                  form.setFieldValue([...prefix, 'timeoutStyle'], undefined)
                                  form.setFieldValue([...prefix, 'malformedPreset'], undefined)
                                } else if (mode === 'malformed') {
                                  form.setFieldValue([...prefix, 'timeoutStyle'], undefined)
                                }
                              }}
                            />
                          </Form.Item>
                          <Typography.Paragraph
                            id={helpId}
                            type="secondary"
                            style={{ marginTop: 0, marginBottom: 8 }}
                          >
                            {faultHelpText(faultMode, timeoutStyle, malformedPreset)}
                          </Typography.Paragraph>
                          {faultMode === 'timeout' ? (
                            <Form.Item
                              name={['responses', branchIndex, 'timeoutStyle']}
                              label="超时方式"
                              rules={[{ required: true, message: '请选择超时方式' }]}
                              style={{ marginBottom: 8 }}
                            >
                              <Radio.Group optionType="button" aria-label="超时方式">
                                <Radio.Button value="close">断连</Radio.Button>
                                <Radio.Button value="gateway">网关 504</Radio.Button>
                              </Radio.Group>
                            </Form.Item>
                          ) : null}
                          {faultMode === 'malformed' ? (
                            <Form.Item
                              name={['responses', branchIndex, 'malformedPreset']}
                              label="畸形预设"
                              rules={[{ required: true, message: '请选择畸形预设' }]}
                              style={{ marginBottom: 8 }}
                            >
                              <Select
                                aria-label="畸形预设"
                                placeholder="请选择畸形预设"
                                options={MALFORMED_PRESET_OPTIONS}
                                style={{ width: '100%' }}
                              />
                            </Form.Item>
                          ) : null}
                          {faultMode ? (
                            <Alert
                              type="warning"
                              showIcon
                              closable={false}
                              title={FAULT_ALERT_MESSAGE}
                              style={{ marginBottom: 8 }}
                            />
                          ) : null}
                          <Form.Item
                            name={['responses', branchIndex, 'delayMs']}
                            label="响应延迟 (ms)"
                            rules={[
                              {
                                validator: async (_, value) => {
                                  const currentFault = form.getFieldValue([
                                    'responses',
                                    branchIndex,
                                    'faultMode',
                                  ]) as FaultMode | undefined
                                  if (
                                    currentFault === 'timeout' &&
                                    (value == null || value === '')
                                  ) {
                                    throw new Error('超时故障必须设置响应延迟')
                                  }
                                  if (value == null || value === '') {
                                    return
                                  }
                                  if (!Number.isInteger(value)) {
                                    throw new Error('请输入整数毫秒')
                                  }
                                  if (value < 1) {
                                    throw new Error('延迟至少 1 毫秒')
                                  }
                                  if (value > 60_000) {
                                    throw new Error('延迟不能超过 60000 毫秒')
                                  }
                                },
                              },
                            ]}
                            extra={
                              faultMode === 'timeout'
                                ? '超时故障必须配置延迟（1–60000 毫秒）；等待后再断连或返回网关 504'
                                : '保存后 Mock 面按配置等待再返回响应；留空表示无延迟'
                            }
                          >
                            <InputNumber
                              precision={0}
                              placeholder="例如 500"
                              style={{ width: '100%' }}
                              aria-label="响应延迟毫秒"
                            />
                          </Form.Item>
                          <Flex gap={4} wrap="wrap" style={{ marginTop: -12, marginBottom: 16 }}>
                            {DELAY_PRESETS.map((ms) => (
                              <Button
                                key={ms}
                                size="small"
                                aria-label={`设置延迟 ${ms} 毫秒`}
                                onClick={() =>
                                  form.setFieldValue(['responses', branchIndex, 'delayMs'], ms)
                                }
                              >
                                {ms}
                              </Button>
                            ))}
                            <Button
                              type="link"
                              size="small"
                              aria-label="清除响应延迟"
                              onClick={() =>
                                form.setFieldValue(
                                  ['responses', branchIndex, 'delayMs'],
                                  undefined,
                                )
                              }
                            >
                              清除延迟
                            </Button>
                          </Flex>
                        </div>
                      ),
                    },
                    {
                      key: 'try-match',
                      label: '试匹配',
                      children: (
                        <TryMatchPanel
                          getDraftConfig={getDraftConfig}
                          endpointId={mode === 'edit' ? initialData?.id : undefined}
                          isDraftPreferred
                          formDirty={formDirty}
                          defaultMethod={watchedMethod ?? initialData?.method}
                          defaultPath={watchedPath ?? initialData?.path}
                        />
                      ),
                    },
                  ]}
                />
                  )
                })()}
              </Card>
              </div>
              )
            })}
          </div>
        </Flex>
      </Form>
    </Drawer>
  )
}

/** Create-mode trigger button + drawer wrapper for list page */
export function CreateEndpointDrawerTrigger({
  existingEndpoints,
  onSaved,
}: {
  existingEndpoints: Endpoint[]
  onSaved: () => void
}) {
  const [open, setOpen] = useState(false)
  return (
    <>
      <Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>
        新建接口
      </Button>
      <EndpointDrawer
        mode="create"
        open={open}
        existingEndpoints={existingEndpoints}
        onSaved={onSaved}
        onClose={() => setOpen(false)}
      />
    </>
  )
}
