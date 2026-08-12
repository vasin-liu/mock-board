import { DeleteOutlined, ReloadOutlined } from '@ant-design/icons'
import {
  Alert,
  App,
  Button,
  Col,
  Collapse,
  DatePicker,
  Descriptions,
  Empty,
  Flex,
  InputNumber,
  Row,
  Select,
  Space,
  Spin,
  Table,
  Tag,
  Tooltip,
  Typography,
} from 'antd'
import type { ColumnsType } from 'antd/es/table'
import type { Dayjs } from 'dayjs'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { listEndpoints, type Endpoint } from '../api/endpoints'
import {
  clearLogs,
  getLog,
  getLogNearMiss,
  listLogs,
  type ListLogsParams,
  type LogOutcome,
  type RenderFailureKind,
  type RequestLogEntry,
} from '../api/logs'
import type { NearMissCandidate } from '../api/tryMatch'
import { METHOD_COLORS } from './EndpointTable'
import { NearMissSection } from './NearMissSection'

const OUTCOME_LABELS: Record<LogOutcome, string> = {
  matched: '正常命中',
  catchall: 'Catchall 兜底',
  global_fallback: '全局兜底',
  no_match: '未匹配',
  delay_saturated: '延迟池饱和',
}

const OUTCOME_COLORS: Record<LogOutcome, string> = {
  matched: 'green',
  catchall: 'gold',
  global_fallback: 'orange',
  no_match: 'default',
  delay_saturated: 'red',
}

const METHOD_OPTIONS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'ANY']

function statusTagColor(code: number): string {
  if (code >= 500) return 'red'
  if (code >= 400) return 'orange'
  if (code >= 300) return 'cyan'
  return 'green'
}

function boolLabel(value?: boolean): string {
  return value ? '是' : '否'
}

function renderFailureKindLabel(kind?: RenderFailureKind | null): string {
  if (kind === 'script') return '脚本'
  if (kind === 'template') return '模板'
  return '—'
}

function formatSnapshotMap(
  value?: Record<string, string | string[]> | null,
): string {
  if (!value || Object.keys(value).length === 0) return '—'
  return JSON.stringify(value, null, 2)
}

function LogExpandPanel({
  record,
  endpointsById,
}: {
  record: RequestLogEntry
  endpointsById: Map<string, Endpoint>
}) {
  const attr = record.attribution
  const endpoint = record.endpointId ? endpointsById.get(record.endpointId) : undefined
  const showStage1 = record.outcome === 'matched' || record.outcome === 'catchall'
  const showStage2 = Boolean(record.branchId)
  const showFallback = ['catchall', 'global_fallback', 'no_match', 'delay_saturated'].includes(
    record.outcome,
  )
  const snapshotPresent = record.requestSnapshotPresent === true

  const [snapshotDetail, setSnapshotDetail] = useState<RequestLogEntry | null>(null)
  const [snapshotLoading, setSnapshotLoading] = useState(snapshotPresent)
  const [snapshotError, setSnapshotError] = useState(false)

  const [nearMisses, setNearMisses] = useState<NearMissCandidate[]>([])
  const [nearMissWarnings, setNearMissWarnings] = useState<string[]>([])
  const [nearMissLoading, setNearMissLoading] = useState(true)
  const [nearMissError, setNearMissError] = useState(false)
  const [nearMissReady, setNearMissReady] = useState(false)

  useEffect(() => {
    if (!snapshotPresent) return
    let cancelled = false
    setSnapshotLoading(true)
    setSnapshotError(false)
    setSnapshotDetail(null)
    void getLog(record.id)
      .then((detail) => {
        if (cancelled) return
        setSnapshotDetail(detail)
        setSnapshotLoading(false)
      })
      .catch(() => {
        if (cancelled) return
        setSnapshotError(true)
        setSnapshotLoading(false)
      })
    return () => {
      cancelled = true
    }
  }, [record.id, snapshotPresent])

  // Always lazy-fetch diagnose on expand (independent of snapshotPresent); refetch every mount (D-04).
  useEffect(() => {
    let cancelled = false
    setNearMissLoading(true)
    setNearMissError(false)
    setNearMissReady(false)
    setNearMisses([])
    setNearMissWarnings([])
    void getLogNearMiss(record.id)
      .then((res) => {
        if (cancelled) return
        setNearMisses(res.nearMisses ?? [])
        setNearMissWarnings(res.warnings ?? [])
        setNearMissLoading(false)
        setNearMissReady(true)
      })
      .catch(() => {
        if (cancelled) return
        setNearMissError(true)
        setNearMissLoading(false)
        setNearMissReady(false)
      })
    return () => {
      cancelled = true
    }
  }, [record.id])

  const matchedRules = [
    ...(attr?.matchedQueryRules ?? []).map((r) => `Query: ${r}`),
    ...(attr?.matchedHeaderRules ?? []).map((r) => `Header: ${r}`),
    ...(attr?.matchedBodyRule ? [`Body: ${attr.matchedBodyRule}`] : []),
  ]

  const truncated =
    snapshotDetail?.requestSnapshotTruncated ?? record.requestSnapshotTruncated === true
  const bodyText = snapshotDetail?.requestBodyText?.trim()
    ? snapshotDetail.requestBodyText
    : '—'

  return (
    <div style={{ padding: 16, background: '#fff', borderLeft: '2px solid #1677ff' }}>
      <Typography.Title level={5} style={{ marginTop: 0 }}>
        请求信息
      </Typography.Title>
      <Descriptions bordered size="small" column={2}>
        <Descriptions.Item label="请求时间">
          {new Date(record.timestamp).toLocaleString('zh-CN')}
        </Descriptions.Item>
        <Descriptions.Item label="客户端 IP">
          <span style={{ fontFamily: 'monospace' }}>{record.clientIp ?? '—'}</span>
        </Descriptions.Item>
        <Descriptions.Item label="方法">{record.method}</Descriptions.Item>
        <Descriptions.Item label="归一化路径">
          <span style={{ fontFamily: 'monospace' }}>{record.normalizedPath}</span>
        </Descriptions.Item>
        <Descriptions.Item label="总耗时">{record.durationMs} ms</Descriptions.Item>
        <Descriptions.Item label="请求体大小">
          {record.requestBodySizeBytes ?? 0} B
        </Descriptions.Item>
        <Descriptions.Item label="请求体超限">
          {boolLabel(record.requestBodyTruncated)}
        </Descriptions.Item>
      </Descriptions>

      {snapshotPresent ? (
        <div data-testid="log-request-snapshot" style={{ marginTop: 24 }}>
          <Typography.Title level={5} style={{ marginTop: 0 }}>
            请求快照
            {truncated && !snapshotLoading && !snapshotError ? (
              <Tag
                color="warning"
                data-testid="log-snapshot-truncated-tag"
                style={{ marginLeft: 8 }}
              >
                已截断
              </Tag>
            ) : null}
          </Typography.Title>
          {snapshotLoading ? (
            <Space>
              <Spin size="small" />
              <Typography.Text type="secondary">加载快照…</Typography.Text>
            </Space>
          ) : null}
          {snapshotError ? (
            <Typography.Text type="danger">快照详情加载失败，请收起后重试</Typography.Text>
          ) : null}
          {!snapshotLoading && !snapshotError && snapshotDetail ? (
            <Descriptions bordered size="small" column={1}>
              <Descriptions.Item label="快照截断">
                {boolLabel(truncated)}
              </Descriptions.Item>
              <Descriptions.Item label="Query">
                <pre
                  style={{
                    margin: 0,
                    fontFamily: 'monospace',
                    whiteSpace: 'pre-wrap',
                    fontSize: 12,
                  }}
                >
                  {formatSnapshotMap(snapshotDetail.requestQuery)}
                </pre>
              </Descriptions.Item>
              <Descriptions.Item label="Header">
                <pre
                  style={{
                    margin: 0,
                    fontFamily: 'monospace',
                    whiteSpace: 'pre-wrap',
                    fontSize: 12,
                  }}
                >
                  {formatSnapshotMap(snapshotDetail.requestHeaders)}
                </pre>
              </Descriptions.Item>
              <Descriptions.Item label="Body">
                <pre
                  data-testid="log-request-snapshot-body"
                  style={{
                    margin: 0,
                    fontFamily: 'monospace',
                    whiteSpace: 'pre-wrap',
                    fontSize: 12,
                  }}
                >
                  {bodyText}
                </pre>
              </Descriptions.Item>
            </Descriptions>
          ) : null}
        </div>
      ) : null}

      <Typography.Title level={5} style={{ marginTop: 24 }}>
        响应信息
      </Typography.Title>
      <Descriptions bordered size="small" column={2}>
        <Descriptions.Item label="状态码">{record.statusCode}</Descriptions.Item>
        <Descriptions.Item label="Content-Type">
          {record.responseContentType ?? '—'}
        </Descriptions.Item>
        <Descriptions.Item label="响应体大小">
          {record.responseBodySizeBytes ?? 0} B
        </Descriptions.Item>
        {record.delayMs != null ? (
          <Descriptions.Item label="配置延迟">{record.delayMs} ms</Descriptions.Item>
        ) : null}
        <Descriptions.Item label="延迟饱和">{boolLabel(record.delaySaturated)}</Descriptions.Item>
        <Descriptions.Item label="动态渲染失败">
          {boolLabel(record.dynamicRenderFailed)}
        </Descriptions.Item>
        {record.dynamicRenderFailed ? (
          <>
            <Descriptions.Item label="失败类型">
              {renderFailureKindLabel(record.renderFailureKind)}
            </Descriptions.Item>
            <Descriptions.Item label="失败原因" span={2}>
              <Typography.Text
                data-testid="log-render-failure-message"
                type={record.renderFailureKind === 'script' ? 'danger' : undefined}
                style={{ fontFamily: 'monospace', whiteSpace: 'pre-wrap' }}
              >
                {record.renderFailureMessage ?? '—'}
              </Typography.Text>
            </Descriptions.Item>
          </>
        ) : null}
      </Descriptions>

      {record.dynamicRenderFailed && record.renderFailureStack?.trim() ? (
        <Collapse
          ghost
          style={{ marginTop: 8 }}
          items={[
            {
              key: 'stack',
              label: (
                <span data-testid="log-render-failure-stack-toggle">查看堆栈</span>
              ),
              children: (
                <pre
                  data-testid="log-render-failure-stack"
                  style={{
                    margin: 0,
                    padding: 16,
                    maxHeight: 240,
                    overflow: 'auto',
                    fontSize: 12,
                    fontFamily: 'monospace',
                    whiteSpace: 'pre-wrap',
                  }}
                >
                  {record.renderFailureStack}
                </pre>
              ),
            },
          ]}
        />
      ) : null}

      <div style={{ marginTop: 24 }}>
        <Space wrap>
          <Tag color={OUTCOME_COLORS[record.outcome]}>{OUTCOME_LABELS[record.outcome]}</Tag>
          <Tag color={statusTagColor(record.statusCode)}>{record.statusCode}</Tag>
        </Space>
      </div>

      {showStage1 ? (
        <>
          <Typography.Title level={5} style={{ marginTop: 24 }}>
            接口匹配（Stage 1）
          </Typography.Title>
          <Descriptions bordered size="small" column={1}>
            <Descriptions.Item label="命中接口">
              {endpoint
                ? `${endpoint.method} ${endpoint.path}`
                : record.endpointId
                  ? record.endpointId
                  : '—'}
            </Descriptions.Item>
            <Descriptions.Item label="配置版本">
              v{attr?.endpointVersion ?? record.endpointVersion ?? '—'}
            </Descriptions.Item>
            {endpoint ? (
              <Descriptions.Item label="优先级">{endpoint.priority}</Descriptions.Item>
            ) : null}
            <Descriptions.Item label="路径匹配类型">
              {attr?.pathMatchType ? <Tag>{attr.pathMatchType}</Tag> : '—'}
            </Descriptions.Item>
            <Descriptions.Item label="计分说明">
              <Typography.Paragraph style={{ marginBottom: 0 }}>
                {attr?.scoringNarrative ?? '—'}
              </Typography.Paragraph>
            </Descriptions.Item>
          </Descriptions>
        </>
      ) : null}

      {showStage2 ? (
        <>
          <Typography.Title level={5} style={{ marginTop: 24 }}>
            分支匹配（Stage 2）
          </Typography.Title>
          {attr?.defaultBranch ? (
            <Tag color="gold" style={{ marginBottom: 8 }}>
              默认分支兜底
            </Tag>
          ) : null}
          <Descriptions bordered size="small" column={1}>
            <Descriptions.Item label="命中分支">
              {record.branchId ?? '—'}
            </Descriptions.Item>
            <Descriptions.Item label="命中规则">
              {matchedRules.length > 0 ? (
                <ul style={{ margin: 0, paddingLeft: 20 }}>
                  {matchedRules.map((rule) => (
                    <li key={rule}>
                      <span style={{ fontFamily: 'monospace' }}>{rule}</span>
                    </li>
                  ))}
                </ul>
              ) : attr?.defaultBranch ? (
                '默认分支兜底 — 所有非默认分支均未命中。'
              ) : (
                '—'
              )}
            </Descriptions.Item>
          </Descriptions>
        </>
      ) : null}

      {showFallback && attr?.explanation ? (
        <>
          <Typography.Title level={5} style={{ marginTop: 24 }}>
            兜底说明
          </Typography.Title>
          <Typography.Paragraph>{attr.explanation}</Typography.Paragraph>
        </>
      ) : null}

      <div style={{ marginTop: 24 }}>
        {nearMissLoading ? (
          <Space>
            <Spin size="small" />
            <Typography.Text type="secondary">加载接近命中…</Typography.Text>
          </Space>
        ) : null}
        {nearMissError ? (
          <Typography.Text type="danger">
            接近命中诊断加载失败，请收起后重试
          </Typography.Text>
        ) : null}
        {nearMissReady ? (
          <>
            {nearMissWarnings.length > 0 ? (
              <Alert
                type="warning"
                showIcon
                data-testid="log-near-miss-honesty"
                message="接近命中诊断不完整"
                description={
                  <span style={{ whiteSpace: 'pre-line' }}>
                    {nearMissWarnings.join('\n')}
                  </span>
                }
                style={{ marginBottom: 8 }}
              />
            ) : null}
            <Typography.Text
              type="secondary"
              data-testid="log-near-miss-config-drift"
              style={{ display: 'block', marginBottom: nearMisses.length > 0 ? 8 : 0 }}
            >
              接近命中按当前接口配置重新计算；日志中的历史命中分支不变。
            </Typography.Text>
            {nearMisses.length > 0 ? (
              <NearMissSection nearMisses={nearMisses} data-testid="log-near-misses" />
            ) : null}
          </>
        ) : null}
      </div>
    </div>
  )
}

function SummaryCell({ record }: { record: RequestLogEntry }) {
  return (
    <Space wrap size={4}>
      <Tag color={OUTCOME_COLORS[record.outcome]}>{OUTCOME_LABELS[record.outcome]}</Tag>
      <Tag color={statusTagColor(record.statusCode)}>{record.statusCode}</Tag>
      {record.delayMs != null ? <Tag color="orange">延迟 {record.delayMs}ms</Tag> : null}
      {record.delaySaturated ? <Tag color="red">延迟饱和</Tag> : null}
      {record.dynamicRenderFailed ? (
        <>
          <Tag color="red" data-testid="log-dynamic-render-failed-tag">
            动态渲染失败
          </Tag>
          {record.renderFailureKind === 'script' ? (
            <Tag color="orange" data-testid="log-render-failure-kind-script">
              脚本
            </Tag>
          ) : null}
          {record.renderFailureKind === 'template' ? (
            <Tag color="geekblue">模板</Tag>
          ) : null}
        </>
      ) : null}
      {record.attributionSummary ? (
        <Typography.Text ellipsis style={{ maxWidth: 280 }}>
          {record.attributionSummary}
        </Typography.Text>
      ) : null}
    </Space>
  )
}

export function CallLogsPage() {
  const { message, modal } = App.useApp()
  const [searchParams, setSearchParams] = useSearchParams()
  const [endpoints, setEndpoints] = useState<Endpoint[]>([])
  const [rows, setRows] = useState<RequestLogEntry[]>([])
  const [total, setTotal] = useState(0)
  const [retentionLimit, setRetentionLimit] = useState(10_000)
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(20)
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [expandedRowKeys, setExpandedRowKeys] = useState<string[]>([])

  const [endpointId, setEndpointId] = useState<string | undefined>(
    () => searchParams.get('endpointId') ?? undefined,
  )
  const [method, setMethod] = useState<string | undefined>()
  const [status, setStatus] = useState<number | undefined>()
  const [timeRange, setTimeRange] = useState<[Dayjs, Dayjs] | null>(null)

  const endpointsById = useMemo(
    () => new Map(endpoints.map((e) => [e.id, e])),
    [endpoints],
  )

  const endpointOptions = useMemo(
    () =>
      endpoints.map((e) => ({
        value: e.id,
        label: `${e.method} ${e.path}`,
      })),
    [endpoints],
  )

  const buildParams = useCallback(
    (overrides: Partial<ListLogsParams> = {}): ListLogsParams => ({
      page: overrides.page ?? page,
      size: overrides.size ?? pageSize,
      endpointId: overrides.endpointId !== undefined ? overrides.endpointId : endpointId,
      method: overrides.method !== undefined ? overrides.method : method,
      status: overrides.status !== undefined ? overrides.status : status,
      from: overrides.from ?? timeRange?.[0]?.toISOString(),
      to: overrides.to ?? timeRange?.[1]?.toISOString(),
    }),
    [endpointId, method, page, pageSize, status, timeRange],
  )

  const fetchLogs = useCallback(
    async (params?: ListLogsParams, options?: { silent?: boolean }) => {
      if (options?.silent) {
        setRefreshing(true)
      } else {
        setLoading(true)
      }
      try {
        const result = await listLogs(params ?? buildParams())
        setRows(result.content)
        setTotal(result.totalElements)
        setRetentionLimit(result.retentionLimit)
        setPage(result.page + 1)
        setPageSize(result.size)
      } catch {
        message.error('调用日志加载失败，请稍后重试')
      } finally {
        setLoading(false)
        setRefreshing(false)
      }
    },
    [buildParams, message],
  )

  useEffect(() => {
    void listEndpoints()
      .then(setEndpoints)
      .catch(() => message.error('接口列表加载失败'))
  }, [message])

  useEffect(() => {
    void fetchLogs({
      page: 1,
      size: pageSize,
      endpointId: searchParams.get('endpointId') ?? undefined,
    })
    // eslint-disable-next-line react-hooks/exhaustive-deps -- initial load only
  }, [])

  const applyFilters = useCallback(
    (next: {
      endpointId?: string
      method?: string
      status?: number
      timeRange?: [Dayjs, Dayjs] | null
      page?: number
      size?: number
    }) => {
      const nextEndpointId = next.endpointId !== undefined ? next.endpointId : endpointId
      const nextMethod = next.method !== undefined ? next.method : method
      const nextStatus = next.status !== undefined ? next.status : status
      const nextRange = next.timeRange !== undefined ? next.timeRange : timeRange
      const nextPage = next.page ?? 1
      const nextSize = next.size ?? pageSize

      if (next.endpointId !== undefined) {
        setEndpointId(next.endpointId)
        const params = new URLSearchParams(searchParams)
        if (next.endpointId) {
          params.set('endpointId', next.endpointId)
        } else {
          params.delete('endpointId')
        }
        setSearchParams(params, { replace: true })
      }
      if (next.method !== undefined) setMethod(next.method)
      if (next.status !== undefined) setStatus(next.status)
      if (next.timeRange !== undefined) setTimeRange(next.timeRange)
      setPage(nextPage)
      if (next.size !== undefined) setPageSize(nextSize)

      void fetchLogs({
        page: nextPage,
        size: nextSize,
        endpointId: nextEndpointId,
        method: nextMethod,
        status: nextStatus,
        from: nextRange?.[0]?.toISOString(),
        to: nextRange?.[1]?.toISOString(),
      })
    },
    [endpointId, fetchLogs, method, pageSize, searchParams, setSearchParams, status, timeRange],
  )

  const handleRefresh = () => {
    void fetchLogs(buildParams(), { silent: true })
  }

  const handleClearAll = () => {
    if (total <= 0) return
    modal.confirm({
      title: '清空全部调用日志？',
      content: `将永久删除所有调用记录（当前共 ${total} 条），此操作无法恢复。`,
      okText: '继续',
      cancelText: '取消',
      onOk: () =>
        new Promise<void>((resolve, reject) => {
          modal.confirm({
            title: '再次确认清空',
            content: '确定要删除全部调用日志吗？',
            okText: '清空全部',
            okType: 'danger',
            cancelText: '取消',
            onOk: async () => {
              try {
                await clearLogs()
                message.success('已清空全部调用日志')
                setExpandedRowKeys([])
                await fetchLogs(buildParams({ page: 1 }))
                resolve()
              } catch {
                message.error('清空失败，请稍后重试')
                reject(new Error('clear failed'))
              }
            },
            onCancel: () => reject(new Error('cancelled')),
          })
        }),
    })
  }

  const columns: ColumnsType<RequestLogEntry> = [
    {
      title: '时间',
      dataIndex: 'timestamp',
      key: 'timestamp',
      width: 168,
      render: (ts: string) => new Date(ts).toLocaleString('zh-CN'),
    },
    {
      title: '方法',
      dataIndex: 'method',
      key: 'method',
      width: 88,
      render: (m: string) => <Tag color={METHOD_COLORS[m] ?? 'default'}>{m}</Tag>,
    },
    {
      title: '路径',
      dataIndex: 'normalizedPath',
      key: 'normalizedPath',
      ellipsis: { showTitle: false },
      render: (path: string) => (
        <Tooltip title={path}>
          <span style={{ fontFamily: 'monospace' }}>{path}</span>
        </Tooltip>
      ),
    },
    {
      title: '状态码',
      dataIndex: 'statusCode',
      key: 'statusCode',
      width: 88,
      render: (code: number) => <Tag color={statusTagColor(code)}>{code}</Tag>,
    },
    {
      title: '结果',
      dataIndex: 'outcome',
      key: 'outcome',
      width: 112,
      render: (outcome: LogOutcome) => (
        <Tag color={OUTCOME_COLORS[outcome]}>{OUTCOME_LABELS[outcome]}</Tag>
      ),
    },
    {
      title: '耗时',
      dataIndex: 'durationMs',
      key: 'durationMs',
      width: 88,
      align: 'right',
      render: (ms: number) => `${ms} ms`,
    },
    {
      title: '归因摘要',
      key: 'summary',
      render: (_: unknown, record) => <SummaryCell record={record} />,
    },
  ]

  const emptyDescription =
    endpointId || method || status || timeRange
      ? '当前筛选条件下暂无记录'
      : '向 Mock 平面发送请求后，记录会出现在此列表。点击「刷新」获取最新数据。'

  return (
    <>
      <Typography.Title level={4} style={{ marginTop: 0 }}>
        调用日志
      </Typography.Title>
      <Typography.Paragraph type="secondary">
        查看 Mock 平面的调用记录与命中归因。仅保留最近 {retentionLimit}{' '}
        条（由服务端配置）。
      </Typography.Paragraph>

      <Flex justify="flex-end" align="center" style={{ marginBottom: 24 }}>
        <Space>
          <Button
            icon={<ReloadOutlined />}
            loading={refreshing}
            onClick={handleRefresh}
            aria-label="刷新"
          >
            刷新
          </Button>
          <Button
            danger
            icon={<DeleteOutlined />}
            disabled={total <= 0}
            onClick={handleClearAll}
            aria-label="清空全部"
          >
            清空全部
          </Button>
        </Space>
      </Flex>

      <Row gutter={16} style={{ marginBottom: 16 }}>
        <Col xs={24} sm={12} md={6}>
          <Typography.Text>接口</Typography.Text>
          <Select
            allowClear
            showSearch
            placeholder="全部接口"
            style={{ width: '100%', marginTop: 4 }}
            options={endpointOptions}
            value={endpointId}
            optionFilterProp="label"
            onChange={(value) => applyFilters({ endpointId: value })}
            aria-label="接口"
          />
        </Col>
        <Col xs={24} sm={12} md={4}>
          <Typography.Text>方法</Typography.Text>
          <Select
            allowClear
            placeholder="全部方法"
            style={{ width: '100%', marginTop: 4 }}
            options={METHOD_OPTIONS.map((m) => ({ value: m, label: m }))}
            value={method}
            onChange={(value) => applyFilters({ method: value })}
            aria-label="方法"
          />
        </Col>
        <Col xs={24} sm={12} md={4}>
          <Typography.Text>状态码</Typography.Text>
          <InputNumber
            min={100}
            max={599}
            placeholder="全部状态码"
            style={{ width: '100%', marginTop: 4 }}
            value={status}
            onChange={(value) => applyFilters({ status: value ?? undefined })}
            aria-label="状态码"
          />
        </Col>
        <Col xs={24} sm={12} md={6}>
          <Typography.Text>时间范围</Typography.Text>
          <DatePicker.RangePicker
            showTime
            placeholder={['选择起止时间', '']}
            style={{ width: '100%', marginTop: 4 }}
            value={timeRange}
            onChange={(range) => {
              if (range?.[0] && range[1]) {
                applyFilters({ timeRange: [range[0], range[1]] })
              } else if (!range) {
                applyFilters({ timeRange: null })
              }
            }}
            aria-label="时间范围"
          />
        </Col>
        <Col xs={24} sm={12} md={4} style={{ display: 'flex', alignItems: 'flex-end' }}>
          <Button
            onClick={() => {
              setSearchParams({}, { replace: true })
              applyFilters({
                endpointId: undefined,
                method: undefined,
                status: undefined,
                timeRange: null,
                page: 1,
              })
            }}
          >
            重置筛选
          </Button>
        </Col>
      </Row>

      <Table<RequestLogEntry>
        rowKey="id"
        columns={columns}
        dataSource={rows}
        loading={loading}
        expandable={{
          expandedRowRender: (record) => (
            <LogExpandPanel record={record} endpointsById={endpointsById} />
          ),
          expandedRowKeys,
          onExpandedRowsChange: (keys) => {
            const next = [...keys]
            setExpandedRowKeys(next.length ? [String(next[next.length - 1])] : [])
          },
        }}
        locale={{
          emptyText: <Empty description={emptyDescription} />,
        }}
        pagination={{
          current: page,
          pageSize,
          total,
          showSizeChanger: true,
          pageSizeOptions: ['20', '50', '100'],
          showTotal: (t) => `共 ${t} 条`,
          onChange: (nextPage, nextSize) => {
            applyFilters({ page: nextPage, size: nextSize })
          },
        }}
      />
    </>
  )
}
