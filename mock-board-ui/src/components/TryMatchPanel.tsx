import { HistoryOutlined, MinusCircleOutlined, PlusOutlined } from '@ant-design/icons'
import {
  Alert,
  Button,
  Descriptions,
  Empty,
  Flex,
  Form,
  Input,
  List,
  Modal,
  Space,
  Tag,
  Tooltip,
  Typography,
} from 'antd'
import { useEffect, useRef, useState } from 'react'
import {
  getLog,
  listLogs,
  type AttributionPayload,
  type SeedCompleteness,
} from '../api/logs'
import {
  TryMatchApiError,
  postTryMatch,
  postTryMatchLive,
  type FailedAssertDetail,
  type NearMissCandidate,
  type TryMatchDraft,
  type TryMatchLiveResponse,
  type TryMatchResponse,
} from '../api/tryMatch'

const LOG_SEED_INCOMPLETE_DESCRIPTION =
  '调用日志仅保存方法与路径，未包含 Query / Header / Body。\n完整分支规则请手动粘贴后运行试匹配。'

const LOG_SEED_QUERY_HEADERS_DESCRIPTION =
  '已填充 Query / Header，但无完整 Body（可能因快照关闭、匹配缓冲超限或请求无体）。\n回放结果可能与线上不一致。'

const LOG_SEED_BODY_PARTIAL_DESCRIPTION =
  '已填充请求快照，但 Body 已截断（「已截断」）。\n完整分支规则可能无法复现。'

const DETAIL_FETCH_ERROR_MESSAGE = '无法加载调用日志详情，请稍后重试'

type KvRow = { name?: string; value?: string }

type SampleFormValues = {
  method?: string
  path?: string
  query?: KvRow[]
  headers?: KvRow[]
  body?: string
}

export type TryMatchPanelProps = {
  /** Draft-first: when present and mappable, POST scope=draft (D-04). */
  getDraftConfig?: () => TryMatchDraft | null | undefined
  /** Saved fallback + log-seed filter (D-05, D-08). Hide seed when absent. */
  endpointId?: string
  /** Drawer always prefers draft when Form is mappable (D-04 / D-10). */
  isDraftPreferred?: boolean
  /** Unsaved drawer form → disable live CTA (D-05 / LIVE-02). */
  formDirty?: boolean
  defaultMethod?: string
  defaultPath?: string
}

function rowsToQuery(rows: KvRow[] | undefined): Record<string, string[]> | undefined {
  if (!rows?.length) return undefined
  const out: Record<string, string[]> = {}
  for (const row of rows) {
    const name = row.name?.trim()
    if (!name) continue
    const list = out[name] ?? (out[name] = [])
    list.push(row.value ?? '')
  }
  return Object.keys(out).length > 0 ? out : undefined
}

function rowsToHeaders(rows: KvRow[] | undefined): Record<string, string> | undefined {
  if (!rows?.length) return undefined
  const out: Record<string, string> = {}
  for (const row of rows) {
    const name = row.name?.trim()
    if (!name) continue
    out[name] = row.value ?? ''
  }
  return Object.keys(out).length > 0 ? out : undefined
}

function queryMapToRows(query: Record<string, string[]> | null | undefined): KvRow[] {
  if (!query) return []
  const rows: KvRow[] = []
  for (const [name, values] of Object.entries(query)) {
    if (!values?.length) {
      rows.push({ name, value: '' })
      continue
    }
    for (const value of values) {
      rows.push({ name, value })
    }
  }
  return rows
}

function headersMapToRows(headers: Record<string, string> | null | undefined): KvRow[] {
  if (!headers) return []
  return Object.entries(headers).map(([name, value]) => ({ name, value }))
}

function defaultWarningForCompleteness(level: SeedCompleteness | undefined): string {
  switch (level) {
    case 'query_headers':
      return LOG_SEED_QUERY_HEADERS_DESCRIPTION
    case 'body_partial':
      return LOG_SEED_BODY_PARTIAL_DESCRIPTION
    case 'method_path_only':
    default:
      return LOG_SEED_INCOMPLETE_DESCRIPTION
  }
}

function warningDescription(
  completeness: SeedCompleteness | undefined,
  warnings: string[] | undefined,
): string {
  if (warnings?.length) {
    return warnings.join('\n')
  }
  return defaultWarningForCompleteness(completeness)
}

function matchedRuleLines(attr?: AttributionPayload | null): string[] {
  if (!attr) return []
  return [
    ...(attr.matchedQueryRules ?? []).map((r) => `Query: ${r}`),
    ...(attr.matchedHeaderRules ?? []).map((r) => `Header: ${r}`),
    ...(attr.matchedBodyRule ? [`Body: ${attr.matchedBodyRule}`] : []),
  ]
}

function isMappableDraft(draft: TryMatchDraft | null | undefined): draft is TryMatchDraft {
  return Boolean(draft?.method?.trim() && draft?.path?.trim() && draft.config != null)
}

function formatTryMatchError(err: unknown): string {
  if (err instanceof TryMatchApiError) {
    if (err.detail) return err.detail
    if (err.status === 0 || err.status >= 500) return '试匹配请求失败，请稍后重试'
    if (err.message.includes('大小') || err.message.includes('超过')) {
      return '试匹配请求体超过大小限制，请缩小 Body 后重试'
    }
    return '试匹配失败：样本或草稿配置无效，请检查方法、路径与分支后重试'
  }
  if (err instanceof Error && err.message) return err.message
  return '试匹配请求失败，请稍后重试'
}

function formatLiveError(err: unknown): string {
  if (err instanceof TryMatchApiError) {
    if (err.detail) return err.detail
    if (err.status === 0 || err.status >= 500) return '真发失败，请稍后重试'
    return '真发被拒绝：需要确认，且仅支持已保存配置'
  }
  if (err instanceof Error && err.message) return err.message
  return '真发失败，请稍后重试'
}

function liveDisableReason(
  endpointId: string | undefined,
  formDirty: boolean,
): string | null {
  if (!endpointId) return '请先保存接口后再真发（仅已保存配置）'
  if (formDirty) return '表单有未保存更改；真发只会打到已保存配置，请先保存'
  return null
}

function OutcomeTags({ result }: { result: TryMatchResponse }) {
  if (!result.matched && !result.defaultBranch) {
    return <Tag>无接口匹配</Tag>
  }
  if (result.defaultBranch) {
    return (
      <Space wrap size={4}>
        <Tag color="gold">默认分支兜底</Tag>
        {(result.branchName || result.branchId) && (
          <Tag>
            {result.branchName ?? result.branchId}
            {result.branchListIndex != null ? ` (#${result.branchListIndex})` : ''}
          </Tag>
        )}
      </Space>
    )
  }
  const label = result.branchName ?? result.branchId ?? '—'
  return (
    <Space wrap size={4}>
      <Tag color="success">命中分支</Tag>
      <Tag>
        {label}
        {result.branchListIndex != null ? ` (#${result.branchListIndex})` : ''}
      </Tag>
    </Space>
  )
}

function failedBodyLine(entry: FailedAssertDetail, index: number): string {
  if (entry.summary?.trim()) return entry.summary
  const parts = [entry.path, entry.op, entry.expected, entry.actual].filter(
    (p): p is string => Boolean(p?.trim()),
  )
  return parts.length > 0 ? parts.join(' ') : `body-${index}`
}

/** Tertiary near-miss List — server summaries only; hide distance (D-07/D-09). */
function NearMissSection({ nearMisses }: { nearMisses: NearMissCandidate[] }) {
  if (nearMisses.length === 0) return null

  return (
    <div data-testid="try-match-near-misses" style={{ marginTop: 16 }}>
      <Typography.Text strong style={{ display: 'block', marginBottom: 8 }}>
        接近命中的分支
      </Typography.Text>
      <List
        size="small"
        split
        dataSource={nearMisses}
        renderItem={(item) => {
          const branchLabel = item.branchName || item.branchId
          return (
            <List.Item>
              <Space direction="vertical" size={4} style={{ width: '100%' }}>
                <div>
                  <Typography.Text strong>{branchLabel}</Typography.Text>
                  <Typography.Text type="secondary" style={{ marginLeft: 8 }}>
                    #{item.branchListIndex}
                  </Typography.Text>
                </div>
                {item.failedQuery?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Query</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedQuery.map((line) => (
                        <li key={`q-${line}`}>
                          <span style={{ fontFamily: 'monospace' }}>{line}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
                {item.failedHeader?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Header</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedHeader.map((line) => (
                        <li key={`h-${line}`}>
                          <span style={{ fontFamily: 'monospace' }}>{line}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
                {item.failedBody?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Body</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedBody.map((entry, idx) => (
                        <li key={`b-${idx}-${entry.summary ?? entry.path ?? idx}`}>
                          <span style={{ fontFamily: 'monospace' }}>
                            {failedBodyLine(entry, idx)}
                          </span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
              </Space>
            </List.Item>
          )
        }}
      />
    </div>
  )
}

function KvList({
  name,
  addLabel,
}: {
  name: 'query' | 'headers'
  addLabel: string
}) {
  return (
    <Form.List name={name}>
      {(fields, { add, remove }) => (
        <>
          {fields.map((field) => (
            <Flex key={field.key} gap={8} align="center" style={{ marginBottom: 8 }}>
              <Form.Item {...field} name={[field.name, 'name']} style={{ flex: 1, marginBottom: 0 }}>
                <Input placeholder="名称" aria-label="名称" />
              </Form.Item>
              <Form.Item {...field} name={[field.name, 'value']} style={{ flex: 1, marginBottom: 0 }}>
                <Input placeholder="值" aria-label="值" />
              </Form.Item>
              <Button
                type="text"
                danger
                icon={<MinusCircleOutlined />}
                aria-label="删除该行"
                onClick={() => remove(field.name)}
              />
            </Flex>
          ))}
          <Button
            type="dashed"
            onClick={() => add({ name: '', value: '' })}
            icon={<PlusOutlined />}
            style={{ marginBottom: 8 }}
          >
            {addLabel}
          </Button>
        </>
      )}
    </Form.List>
  )
}

/** Matching Studio try-match: paste/seed sample → dry-run → attribution (TRY-01..04). */
export function TryMatchPanel({
  getDraftConfig,
  endpointId,
  isDraftPreferred: _isDraftPreferred = false,
  formDirty = false,
  defaultMethod,
  defaultPath,
}: TryMatchPanelProps) {
  const [form] = Form.useForm<SampleFormValues>()
  const [sampleReady, setSampleReady] = useState(
    () => Boolean(defaultMethod?.trim() && defaultPath?.trim()),
  )
  const [loading, setLoading] = useState(false)
  const [liveLoading, setLiveLoading] = useState(false)
  const liveInFlightRef = useRef(false)
  const [liveModalOpen, setLiveModalOpen] = useState(false)
  const [seedLoading, setSeedLoading] = useState(false)
  const [seedWarningVisible, setSeedWarningVisible] = useState(false)
  const [seedWarningDescription, setSeedWarningDescription] = useState(
    LOG_SEED_INCOMPLETE_DESCRIPTION,
  )
  const [emptyLogsMessage, setEmptyLogsMessage] = useState<string | null>(null)
  const [result, setResult] = useState<TryMatchResponse | null>(null)
  const [liveResult, setLiveResult] = useState<TryMatchLiveResponse | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [liveError, setLiveError] = useState<string | null>(null)
  const [ran, setRan] = useState(false)

  const canRun = sampleReady && !loading && !liveLoading
  const liveGateReason = liveDisableReason(endpointId, formDirty)
  const canLive =
    Boolean(endpointId) && !formDirty && sampleReady && !loading && !liveLoading

  function syncSampleReady(values: SampleFormValues) {
    setSampleReady(Boolean(values.method?.trim() && values.path?.trim()))
  }

  function buildSampleFromForm() {
    const values = form.getFieldsValue(true) as SampleFormValues
    const sampleMethod = values.method?.trim() ?? ''
    const samplePath = values.path?.trim() ?? ''
    if (!sampleMethod || !samplePath) return null
    return {
      method: sampleMethod,
      path: samplePath,
      query: rowsToQuery(values.query),
      headers: rowsToHeaders(values.headers),
      body: values.body?.trim() ? values.body : undefined,
    }
  }

  // Prefill method/path from Form identity when sample fields are still empty (D-10).
  useEffect(() => {
    const values = form.getFieldsValue(true) as SampleFormValues
    const updates: Partial<SampleFormValues> = {}
    if (!values.method?.trim() && defaultMethod?.trim()) {
      updates.method = defaultMethod
    }
    if (!values.path?.trim() && defaultPath?.trim()) {
      updates.path = defaultPath
    }
    if (Object.keys(updates).length === 0) return
    const next = { ...values, ...updates }
    form.setFieldsValue(updates)
    syncSampleReady(next)
  }, [defaultMethod, defaultPath, form])

  async function handleLogSeed() {
    if (!endpointId) return
    setSeedLoading(true)
    setEmptyLogsMessage(null)
    try {
      const page = await listLogs({ endpointId, page: 1, size: 20 })
      const newest = page.content[0]
      if (!newest) {
        setSeedWarningVisible(false)
        setEmptyLogsMessage('该接口暂无调用日志可填充')
        return
      }

      let detail
      try {
        detail = await getLog(newest.id)
      } catch {
        setSeedWarningVisible(false)
        setEmptyLogsMessage(DETAIL_FETCH_ERROR_MESSAGE)
        return
      }

      const completeness = detail.seedCompleteness ?? 'method_path_only'
      const next: SampleFormValues = {
        method: detail.method,
        path: detail.normalizedPath,
        query: queryMapToRows(detail.requestQuery),
        headers: headersMapToRows(detail.requestHeaders),
        body: detail.requestBodyText ?? '',
      }
      form.setFieldsValue(next)
      syncSampleReady(next)

      const showWarning = completeness !== 'body_full'
      setSeedWarningVisible(showWarning)
      if (showWarning) {
        setSeedWarningDescription(warningDescription(completeness, detail.warnings))
      }
    } catch {
      setEmptyLogsMessage('该接口暂无调用日志可填充')
      setSeedWarningVisible(false)
    } finally {
      setSeedLoading(false)
    }
  }

  async function handleRun() {
    const sample = buildSampleFromForm()
    if (!sample) return

    const draft = getDraftConfig?.()
    const useDraft = isMappableDraft(draft)

    setLoading(true)
    setError(null)
    try {
      const response = await postTryMatch({
        sample,
        ...(useDraft
          ? { scope: 'draft' as const, draft }
          : { scope: 'endpoint' as const, endpointId }),
      })
      setResult(response)
      setRan(true)
    } catch (err) {
      setError(formatTryMatchError(err))
      setRan(true)
      setResult(null)
    } finally {
      setLoading(false)
    }
  }

  function handleLiveOpen() {
    if (!canLive) return
    setLiveModalOpen(true)
  }

  function handleLiveCancel() {
    if (liveLoading) return
    setLiveModalOpen(false)
  }

  async function handleLiveConfirm() {
    if (liveInFlightRef.current || liveLoading) return
    const sample = buildSampleFromForm()
    if (!sample) return

    liveInFlightRef.current = true
    setLiveLoading(true)
    setLiveError(null)
    try {
      const response = await postTryMatchLive({
        confirm: true,
        sample,
        timeoutMs: 5000,
      })
      setLiveResult(response)
      setLiveModalOpen(false)
    } catch (err) {
      setLiveError(formatLiveError(err))
      setLiveResult(null)
      setLiveModalOpen(false)
    } finally {
      liveInFlightRef.current = false
      setLiveLoading(false)
    }
  }

  const attr = result?.attribution
  const rules = matchedRuleLines(attr)
  const showFallback =
    Boolean(attr?.explanation) &&
    (Boolean(result?.defaultBranch) || !result?.matched || Boolean(attr?.defaultBranch))

  const sampleValues = form.getFieldsValue(true) as SampleFormValues
  const targetMethod = (sampleValues.method?.trim() || defaultMethod || '—').toUpperCase()
  const targetPath = sampleValues.path?.trim() || defaultPath || '—'

  const liveButton = (
    <Button
      danger
      data-testid="try-match-live"
      aria-label="真发到 Mock 面"
      disabled={!canLive}
      onClick={handleLiveOpen}
    >
      真发到 Mock 面
    </Button>
  )

  return (
    <div data-testid="try-match-panel" style={{ minHeight: 160, paddingTop: 8 }}>
      <Typography.Title level={5} style={{ marginTop: 0 }}>
        试匹配（不发真实请求）
      </Typography.Title>
      <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 16 }}>
        评估匹配规则与归因；不发送真实 Mock 请求。
      </Typography.Text>

      <Typography.Title level={5} style={{ marginTop: 0 }}>
        样本请求
      </Typography.Title>

      <Form
        form={form}
        layout="vertical"
        initialValues={{
          method: defaultMethod ?? '',
          path: defaultPath ?? '',
          query: [],
          headers: [],
          body: '',
        }}
        onValuesChange={(_, all) => syncSampleReady(all)}
        style={{ marginBottom: 16 }}
      >
        <Flex gap={8} wrap="wrap" style={{ marginBottom: 0 }}>
          <Form.Item
            name="method"
            label="方法"
            style={{ marginBottom: 8, minWidth: 120, flex: '0 0 120px' }}
            rules={[{ required: true, message: '请填写方法和路径后再运行试匹配' }]}
          >
            <Input placeholder="GET" aria-label="方法" />
          </Form.Item>
          <Form.Item
            name="path"
            label="路径"
            style={{ marginBottom: 8, flex: 1, minWidth: 200 }}
            rules={[{ required: true, message: '请填写方法和路径后再运行试匹配' }]}
          >
            <Input placeholder="/api/example" aria-label="路径" />
          </Form.Item>
        </Flex>

        <Typography.Text strong style={{ display: 'block', marginBottom: 8 }}>
          Query
        </Typography.Text>
        <KvList name="query" addLabel="添加 Query" />

        <Typography.Text strong style={{ display: 'block', marginBottom: 8, marginTop: 8 }}>
          Header
        </Typography.Text>
        <KvList name="headers" addLabel="添加 Header" />

        <Form.Item name="body" label="Body" style={{ marginBottom: 8, marginTop: 8 }}>
          <Input.TextArea rows={4} placeholder="可选；JSON 或其他原文" aria-label="Body" />
        </Form.Item>
      </Form>

      {endpointId ? (
        <div style={{ marginBottom: 16 }}>
          <Button
            data-testid="try-match-log-seed"
            aria-label="从最近调用日志填充"
            icon={<HistoryOutlined />}
            loading={seedLoading}
            onClick={() => void handleLogSeed()}
          >
            从最近调用日志填充
          </Button>
          {emptyLogsMessage ? (
            <Typography.Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
              {emptyLogsMessage}
            </Typography.Text>
          ) : null}
          {seedWarningVisible ? (
            <Alert
              type="warning"
              showIcon
              data-testid="try-match-log-seed-warning"
              message="日志填充不完整"
              description={
                <span style={{ whiteSpace: 'pre-line' }}>{seedWarningDescription}</span>
              }
              style={{ marginTop: 8, marginBottom: 0 }}
            />
          ) : null}
        </div>
      ) : null}

      <Space wrap size={8} style={{ marginBottom: 16 }}>
        <Button
          type="primary"
          data-testid="try-match-run"
          loading={loading}
          disabled={!canRun}
          onClick={() => void handleRun()}
        >
          运行试匹配
        </Button>
        {liveGateReason ? (
          <Tooltip title={liveGateReason}>
            <span>{liveButton}</span>
          </Tooltip>
        ) : (
          liveButton
        )}
      </Space>

      <Modal
        title="确认真发到 Mock 面"
        open={liveModalOpen}
        onCancel={handleLiveCancel}
        onOk={() => handleLiveConfirm()}
        okText="确认真发"
        cancelText="取消"
        okButtonProps={{
          danger: true,
          loading: liveLoading,
          'data-testid': 'try-match-live-confirm',
        }}
        cancelButtonProps={{
          disabled: liveLoading,
          'data-testid': 'try-match-live-cancel',
        }}
        maskClosable={!liveLoading}
        keyboard={!liveLoading}
        destroyOnHidden
      >
        <div data-testid="try-match-live-modal">
          <Typography.Paragraph>
            将按当前样本请求命中本服务已保存配置的 mock 面，并产生以下副作用：
          </Typography.Paragraph>
          <ul style={{ margin: '0 0 8px', paddingLeft: 20 }}>
            <li>将写入调用日志</li>
            <li>可能触发延迟 / 超时 / RST / 畸形故障</li>
            <li>将执行模板或脚本</li>
          </ul>
          <Typography.Paragraph style={{ fontFamily: 'monospace', marginBottom: 8 }}>
            {`目标：本服务 mock 面（127.0.0.1 / mock.port，默认 8081）· ${targetMethod} ${targetPath}`}
          </Typography.Paragraph>
          <Typography.Paragraph type="secondary" style={{ marginBottom: 0 }}>
            真发仅使用已保存配置，不会使用未保存草稿。
          </Typography.Paragraph>
        </div>
      </Modal>

      {error ? (
        <Alert
          type="error"
          showIcon
          message={error}
          style={{ marginBottom: 16 }}
        />
      ) : null}

      {liveError ? (
        <Alert
          type="error"
          showIcon
          message={liveError}
          style={{ marginBottom: 16 }}
        />
      ) : null}

      {!ran && !result ? (
        <Empty
          description={
            <Flex vertical gap={8} align="center">
              <Typography.Text>尚未运行试匹配</Typography.Text>
              <Typography.Text type="secondary">
                粘贴或填充样本请求后，点击「运行试匹配」。仅评估匹配，不会调用 Mock
                面，也不会写入调用日志。
              </Typography.Text>
            </Flex>
          }
        />
      ) : null}

      {result ? (
        <div
          data-testid="try-match-result"
          style={{
            borderLeft: '2px solid #1677ff',
            paddingLeft: 16,
            marginTop: 8,
          }}
        >
          <Flex align="center" gap={8} wrap="wrap" style={{ marginBottom: 8 }}>
            <Typography.Title level={5} style={{ margin: 0 }}>
              试匹配结果
            </Typography.Title>
            {result.scopeUsed === 'draft' ? (
              <Tag color="processing" data-testid="try-match-source-draft">
                未保存草稿
              </Tag>
            ) : (
              <Tag color="success" data-testid="try-match-source-saved">
                已保存
              </Tag>
            )}
          </Flex>

          <div style={{ marginBottom: 16 }}>
            <OutcomeTags result={result} />
          </div>

          <Descriptions bordered size="small" column={1}>
            {result.statusCode != null ? (
              <Descriptions.Item label="配置状态码">{result.statusCode}</Descriptions.Item>
            ) : null}
            {attr?.scoringNarrative ? (
              <Descriptions.Item label="计分说明">
                <Typography.Paragraph style={{ marginBottom: 0 }}>
                  {attr.scoringNarrative}
                </Typography.Paragraph>
              </Descriptions.Item>
            ) : null}
            {rules.length > 0 || result.matched ? (
              <Descriptions.Item label="命中规则">
                {rules.length > 0 ? (
                  <ul style={{ margin: 0, paddingLeft: 20 }}>
                    {rules.map((rule) => (
                      <li key={rule}>
                        <span style={{ fontFamily: 'monospace' }}>{rule}</span>
                      </li>
                    ))}
                  </ul>
                ) : result.defaultBranch ? (
                  '默认分支兜底 — 所有非默认分支均未命中。'
                ) : (
                  '—'
                )}
              </Descriptions.Item>
            ) : null}
            {showFallback && attr?.explanation ? (
              <Descriptions.Item label="兜底说明">
                <Typography.Paragraph style={{ marginBottom: 0 }}>
                  {attr.explanation}
                </Typography.Paragraph>
              </Descriptions.Item>
            ) : null}
          </Descriptions>

          {result.nearMisses && result.nearMisses.length > 0 ? (
            <NearMissSection nearMisses={result.nearMisses} />
          ) : null}
        </div>
      ) : null}

      {liveResult ? (
        <div data-testid="try-match-live-result" style={{ marginTop: 16 }}>
          <Tag>{'已保存配置 · mock 面'}</Tag>
          <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 8 }}>
            可与上方试匹配结果的分支对照（已保存配置下应一致）。
          </Typography.Paragraph>
          <Descriptions bordered size="small" column={1}>
            <Descriptions.Item label="status">{liveResult.status}</Descriptions.Item>
            {liveResult.contentType ? (
              <Descriptions.Item label="content-type">{liveResult.contentType}</Descriptions.Item>
            ) : null}
            {liveResult.durationMs != null ? (
              <Descriptions.Item label="duration">{liveResult.durationMs} ms</Descriptions.Item>
            ) : null}
            {liveResult.bodyPreview != null ? (
              <Descriptions.Item label="body">
                <Typography.Paragraph
                  style={{ marginBottom: 0, fontFamily: 'monospace', whiteSpace: 'pre-wrap' }}
                >
                  {liveResult.bodyPreview}
                </Typography.Paragraph>
              </Descriptions.Item>
            ) : null}
          </Descriptions>
          {liveResult.warnings && liveResult.warnings.length > 0 ? (
            <Alert
              type="warning"
              showIcon
              message={liveResult.warnings.join('\n')}
              style={{ marginTop: 8 }}
            />
          ) : null}
        </div>
      ) : null}
    </div>
  )
}
