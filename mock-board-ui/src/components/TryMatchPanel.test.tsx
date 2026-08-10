import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { RequestLogEntry, RequestLogPage } from '../api/logs'
import type { TryMatchResponse } from '../api/tryMatch'
import { TryMatchPanel, type TryMatchPanelProps } from './TryMatchPanel'

const postTryMatch = vi.hoisted(() => vi.fn())
const postTryMatchLive = vi.hoisted(() => vi.fn())
const listLogs = vi.hoisted(() => vi.fn())
const getLog = vi.hoisted(() => vi.fn())

vi.mock('../api/tryMatch', () => ({
  postTryMatch,
  postTryMatchLive,
  TryMatchApiError: class TryMatchApiError extends Error {
    status: number
    detail?: string
    constructor(status: number, detail?: string) {
      super(detail ?? `tryMatch failed: ${status}`)
      this.name = 'TryMatchApiError'
      this.status = status
      this.detail = detail
    }
  },
}))

vi.mock('../api/logs', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api/logs')>()
  return { ...actual, listLogs, getLog }
})

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  postTryMatch.mockReset()
  postTryMatchLive.mockReset()
  listLogs.mockReset()
  getLog.mockReset()
})

function renderPanel(props: TryMatchPanelProps = {}) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }} wave={{ disabled: true }}>
      <TryMatchPanel {...props} />
    </ConfigProvider>,
  )
}

function fillMethodPath(method: string, path: string) {
  fireEvent.change(screen.getByLabelText('方法'), { target: { value: method } })
  fireEvent.change(screen.getByLabelText('路径'), { target: { value: path } })
}

function draftHitResponse(overrides: Partial<TryMatchResponse> = {}): TryMatchResponse {
  return {
    matched: true,
    scopeUsed: 'draft',
    branchId: 'vip',
    branchName: 'VIP 分支',
    branchListIndex: 0,
    defaultBranch: false,
    statusCode: 200,
    attribution: {
      scoringNarrative: '在候选接口中按方法特异性选中',
      matchedQueryRules: ['tier=vip'],
      matchedHeaderRules: ['X-Token=*'],
      matchedBodyRule: '$.ok == true',
      explanation: null,
    },
    warnings: [],
    ...overrides,
  }
}

function listPage(row: Partial<RequestLogEntry> & Pick<RequestLogEntry, 'id'>): RequestLogPage {
  return {
    content: [
      {
        timestamp: '2026-08-01T00:00:00Z',
        method: 'POST',
        normalizedPath: '/api/pay/checkout',
        statusCode: 200,
        outcome: 'matched',
        durationMs: 12,
        endpointId: 'ep-1',
        ...row,
      },
    ],
    totalElements: 1,
    page: 0,
    size: 20,
    retentionLimit: 1000,
  }
}

describe('TryMatchPanel', () => {
  it('exposes try-match-panel and locked title; idle empty before first run', () => {
    renderPanel()

    expect(screen.getByTestId('try-match-panel')).toBeInTheDocument()
    expect(screen.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
    expect(screen.getByText('尚未运行试匹配')).toBeInTheDocument()
    expect(screen.queryByText(/即将提供/)).not.toBeInTheDocument()
  })

  it('disables 运行试匹配 when method or path empty; enables when both filled', () => {
    renderPanel()

    const runButton = screen.getByTestId('try-match-run')
    expect(runButton).toBeDisabled()

    fireEvent.change(screen.getByLabelText('方法'), { target: { value: 'GET' } })
    expect(runButton).toBeDisabled()

    fireEvent.change(screen.getByLabelText('路径'), { target: { value: '/api/example' } })
    expect(runButton).toBeEnabled()
  })

  it('runs try-match and shows attribution vocabulary from server payload', async () => {
    postTryMatch.mockResolvedValue(draftHitResponse())

    renderPanel({
      getDraftConfig: () => ({
        method: 'GET',
        path: '/api/pay',
        priority: 5,
        config: { responses: [{ id: 'vip', enabled: true, isDefault: false }] },
      }),
    })

    fillMethodPath('GET', '/api/pay')
    fireEvent.click(screen.getByRole('button', { name: '运行试匹配' }))

    await waitFor(() => {
      expect(screen.getByTestId('try-match-result')).toBeInTheDocument()
    })

    expect(postTryMatch).toHaveBeenCalledWith(
      expect.objectContaining({
        scope: 'draft',
        sample: expect.objectContaining({ method: 'GET', path: '/api/pay' }),
      }),
    )

    expect(screen.getByText('计分说明')).toBeInTheDocument()
    expect(screen.getByText('在候选接口中按方法特异性选中')).toBeInTheDocument()
    expect(screen.getByText('命中规则')).toBeInTheDocument()
    expect(screen.getByText('Query: tier=vip')).toBeInTheDocument()
    expect(screen.getByText('Header: X-Token=*')).toBeInTheDocument()
    expect(screen.getByText('Body: $.ok == true')).toBeInTheDocument()
    expect(screen.getByText('命中分支')).toBeInTheDocument()
    expect(screen.getByText(/VIP 分支/)).toBeInTheDocument()
    expect(screen.getByText('配置状态码')).toBeInTheDocument()
    expect(screen.getByText('200')).toBeInTheDocument()
  })

  it('shows 未保存草稿 Tag when scopeUsed is draft', async () => {
    postTryMatch.mockResolvedValue(draftHitResponse({ scopeUsed: 'draft' }))

    renderPanel({
      getDraftConfig: () => ({
        method: 'POST',
        path: '/draft',
        priority: 1,
        config: { responses: [] },
      }),
    })

    fillMethodPath('POST', '/draft')
    fireEvent.click(screen.getByTestId('try-match-run'))

    await waitFor(() => {
      expect(screen.getByText('未保存草稿')).toBeInTheDocument()
    })
    expect(screen.queryByText('已保存')).not.toBeInTheDocument()
  })

  it('shows 已保存 Tag when scopeUsed is endpoint', async () => {
    postTryMatch.mockResolvedValue(
      draftHitResponse({
        scopeUsed: 'endpoint',
        matched: false,
        defaultBranch: false,
        branchId: null,
        branchName: null,
        statusCode: null,
        attribution: {
          explanation: '无接口匹配该样本请求',
          scoringNarrative: null,
        },
      }),
    )

    renderPanel({ endpointId: 'ep-1' })

    fillMethodPath('GET', '/saved')
    fireEvent.click(screen.getByTestId('try-match-run'))

    await waitFor(() => {
      expect(screen.getByText('已保存')).toBeInTheDocument()
    })
    expect(screen.getByText('无接口匹配')).toBeInTheDocument()
    expect(screen.getByText('兜底说明')).toBeInTheDocument()
    expect(screen.getByText('无接口匹配该样本请求')).toBeInTheDocument()
    expect(postTryMatch).toHaveBeenCalledWith(
      expect.objectContaining({
        scope: 'endpoint',
        endpointId: 'ep-1',
      }),
    )
  })

  it('shows 默认分支兜底 Tag when defaultBranch is true', async () => {
    postTryMatch.mockResolvedValue(
      draftHitResponse({
        matched: true,
        defaultBranch: true,
        branchId: 'def',
        branchName: '默认',
        attribution: {
          scoringNarrative: '落在默认分支',
          defaultBranch: true,
          explanation: '所有非默认分支均未命中',
        },
      }),
    )

    renderPanel({
      getDraftConfig: () => ({
        method: 'GET',
        path: '/x',
        priority: 1,
        config: { responses: [{ id: 'def', enabled: true, isDefault: true }] },
      }),
      defaultMethod: 'GET',
      defaultPath: '/x',
    })

    expect(screen.getByTestId('try-match-run')).toBeEnabled()
    fireEvent.click(screen.getByTestId('try-match-run'))

    await waitFor(() => {
      expect(screen.getByText('默认分支兜底')).toBeInTheDocument()
    })
    expect(screen.getByText('兜底说明')).toBeInTheDocument()
  })

  it('hides log-seed control when endpointId is absent', () => {
    renderPanel()
    expect(screen.queryByTestId('try-match-log-seed')).not.toBeInTheDocument()
  })

  it('seeds method/path from newest log via getLog and shows incomplete warning Alert', async () => {
    listLogs.mockResolvedValue(
      listPage({
        id: 'log-1',
        requestSnapshotPresent: false,
        seedCompleteness: 'method_path_only',
      }),
    )
    getLog.mockResolvedValue({
      id: 'log-1',
      timestamp: '2026-08-01T00:00:00Z',
      method: 'POST',
      normalizedPath: '/api/pay/checkout',
      statusCode: 200,
      outcome: 'matched',
      durationMs: 12,
      endpointId: 'ep-1',
      requestSnapshotPresent: false,
      seedCompleteness: 'method_path_only',
      warnings: [
        '调用日志仅保存方法与路径，未包含 Query / Header / Body。\n完整分支规则请手动粘贴后运行试匹配。',
      ],
    } satisfies RequestLogEntry)

    renderPanel({ endpointId: 'ep-1' })

    expect(screen.getByTestId('try-match-log-seed')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /从最近调用日志填充/ })).toBeInTheDocument()

    fireEvent.click(screen.getByTestId('try-match-log-seed'))

    await waitFor(() => {
      expect(listLogs).toHaveBeenCalledWith(expect.objectContaining({ endpointId: 'ep-1' }))
      expect(getLog).toHaveBeenCalledWith('log-1')
    })

    await waitFor(() => {
      expect(screen.getByLabelText('方法')).toHaveValue('POST')
      expect(screen.getByLabelText('路径')).toHaveValue('/api/pay/checkout')
    })

    const warning = screen.getByTestId('try-match-log-seed-warning')
    expect(warning).toBeInTheDocument()
    expect(warning).toHaveTextContent(
      '调用日志仅保存方法与路径，未包含 Query / Header / Body。',
    )
    expect(warning).toHaveTextContent('完整分支规则请手动粘贴后运行试匹配。')
    expect(screen.getByTestId('try-match-run')).toBeEnabled()
  })

  it('shows empty-logs message and keeps editors usable when list has no rows', async () => {
    listLogs.mockResolvedValue({
      content: [],
      totalElements: 0,
      page: 0,
      size: 20,
      retentionLimit: 1000,
    } satisfies RequestLogPage)

    renderPanel({ endpointId: 'ep-empty' })

    fireEvent.click(screen.getByTestId('try-match-log-seed'))

    await waitFor(() => {
      expect(screen.getByText('该接口暂无调用日志可填充')).toBeInTheDocument()
    })
    expect(getLog).not.toHaveBeenCalled()
    expect(screen.queryByTestId('try-match-log-seed-warning')).not.toBeInTheDocument()
    expect(screen.getByLabelText('方法')).toBeEnabled()
    expect(screen.getByLabelText('路径')).toBeEnabled()
  })

  it('shows detail-fetch failure message when getLog rejects', async () => {
    listLogs.mockResolvedValue(listPage({ id: 'log-fail' }))
    getLog.mockRejectedValue(new Error('getLog failed: 404'))

    renderPanel({ endpointId: 'ep-1' })
    fireEvent.click(screen.getByTestId('try-match-log-seed'))

    await waitFor(() => {
      expect(screen.getByText('无法加载调用日志详情，请稍后重试')).toBeInTheDocument()
    })
    expect(screen.queryByTestId('try-match-log-seed-warning')).not.toBeInTheDocument()
  })

  // Phase 20 — SNAP-03 completeness Alert matrix (D-12/D-13/D-16)
  describe('Phase 20 snapshot seed', () => {
    beforeEach(() => {
      listLogs.mockResolvedValue(
        listPage({
          id: 'log-snap-1',
          requestSnapshotPresent: true,
        }),
      )
    })

    it('BODY_FULL seed fills form and shows no warning Alert', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        timestamp: '2026-08-01T00:00:00Z',
        method: 'POST',
        normalizedPath: '/api/pay/checkout',
        statusCode: 200,
        outcome: 'matched',
        durationMs: 12,
        endpointId: 'ep-1',
        seedCompleteness: 'body_full',
        requestSnapshotPresent: true,
        requestSnapshotTruncated: false,
        warnings: [],
        requestBodyText: '{"ok":true}',
        requestQuery: { tier: ['vip'] },
        requestHeaders: { 'x-token': 't' },
      } satisfies RequestLogEntry)

      renderPanel({ endpointId: 'ep-1' })
      fireEvent.click(screen.getByTestId('try-match-log-seed'))

      await waitFor(() => {
        expect(getLog).toHaveBeenCalledWith('log-snap-1')
      })

      await waitFor(() => {
        expect(screen.getByLabelText('方法')).toHaveValue('POST')
        expect(screen.getByLabelText('路径')).toHaveValue('/api/pay/checkout')
        expect(screen.getByLabelText('Body')).toHaveValue('{"ok":true}')
      })

      expect(screen.getByDisplayValue('tier')).toBeInTheDocument()
      expect(screen.getByDisplayValue('vip')).toBeInTheDocument()
      expect(screen.getByDisplayValue('x-token')).toBeInTheDocument()
      expect(screen.getByDisplayValue('t')).toBeInTheDocument()
      expect(screen.queryByTestId('try-match-log-seed-warning')).not.toBeInTheDocument()
    })

    it('BODY_PARTIAL seed shows truncated Alert after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        timestamp: '2026-08-01T00:00:00Z',
        method: 'POST',
        normalizedPath: '/api/pay/checkout',
        statusCode: 200,
        outcome: 'matched',
        durationMs: 12,
        seedCompleteness: 'body_partial',
        requestSnapshotPresent: true,
        requestSnapshotTruncated: true,
        requestBodyText: '{"partial":',
        warnings: [
          '已填充请求快照，但 Body 已截断（「已截断」）。\n完整分支规则可能无法复现。',
        ],
      } satisfies RequestLogEntry)

      renderPanel({ endpointId: 'ep-1' })
      fireEvent.click(screen.getByTestId('try-match-log-seed'))

      await waitFor(() => {
        expect(screen.getByLabelText('Body')).toHaveValue('{"partial":')
      })

      const warning = screen.getByTestId('try-match-log-seed-warning')
      expect(warning).toBeInTheDocument()
      expect(within(warning).getByText('日志填充不完整')).toBeInTheDocument()
      expect(warning).toHaveTextContent('已填充请求快照，但 Body 已截断')
      expect(warning).toHaveTextContent('完整分支规则可能无法复现')
    })

    it('QUERY_HEADERS seed warns when body absent after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        timestamp: '2026-08-01T00:00:00Z',
        method: 'GET',
        normalizedPath: '/api/pay/checkout',
        statusCode: 200,
        outcome: 'matched',
        durationMs: 12,
        seedCompleteness: 'query_headers',
        requestSnapshotPresent: true,
        requestQuery: { a: ['1'] },
        requestHeaders: { accept: 'application/json' },
        requestBodyText: null,
        warnings: [],
      } satisfies RequestLogEntry)

      renderPanel({ endpointId: 'ep-1' })
      fireEvent.click(screen.getByTestId('try-match-log-seed'))

      await waitFor(() => {
        expect(screen.getByDisplayValue('a')).toBeInTheDocument()
        expect(screen.getByDisplayValue('1')).toBeInTheDocument()
        expect(screen.getByDisplayValue('accept')).toBeInTheDocument()
      })

      expect(screen.getByLabelText('Body')).toHaveValue('')
      const warning = screen.getByTestId('try-match-log-seed-warning')
      expect(warning).toHaveTextContent('已填充 Query / Header，但无完整 Body')
      expect(warning).toHaveTextContent('回放结果可能与线上不一致')
    })

    it('METHOD_PATH_ONLY keeps Phase 18 incomplete copy after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        timestamp: '2026-08-01T00:00:00Z',
        method: 'POST',
        normalizedPath: '/api/pay/checkout',
        statusCode: 200,
        outcome: 'matched',
        durationMs: 12,
        seedCompleteness: 'method_path_only',
        requestSnapshotPresent: false,
        warnings: [],
      } satisfies RequestLogEntry)

      renderPanel({ endpointId: 'ep-1' })
      fireEvent.click(screen.getByTestId('try-match-log-seed'))

      await waitFor(() => {
        expect(screen.getByLabelText('方法')).toHaveValue('POST')
      })

      const warning = screen.getByTestId('try-match-log-seed-warning')
      expect(warning).toHaveTextContent(
        '调用日志仅保存方法与路径，未包含 Query / Header / Body。',
      )
      expect(warning).toHaveTextContent('完整分支规则请手动粘贴后运行试匹配。')
    })
  })

  // Phase 21 — near-miss List + Chinese copy (D-09/D-10/D-11)
  describe('Phase 21 near-miss', () => {
    const draftConfig = () => ({
      method: 'GET',
      path: '/api/pay',
      priority: 5,
      config: { responses: [{ id: 'vip', enabled: true, isDefault: false }] },
    })

    async function runWithNearMisses(overrides: Partial<TryMatchResponse> = {}) {
      postTryMatch.mockResolvedValue(draftHitResponse(overrides))
      renderPanel({ getDraftConfig: draftConfig })
      fillMethodPath('GET', '/api/pay')
      fireEvent.click(screen.getByTestId('try-match-run'))
      await waitFor(() => {
        expect(screen.getByTestId('try-match-result')).toBeInTheDocument()
      })
      await waitFor(() => {
        expect(screen.getByTestId('try-match-run')).not.toHaveClass('ant-btn-loading')
      })
    }

    it('nearMisses length > 0 shows section title and branch label under try-match-near-misses', async () => {
      await runWithNearMisses({
        nearMisses: [
          {
            endpointId: 'ep-1',
            branchId: 'runner-up',
            branchName: '接近分支 A',
            branchListIndex: 2,
            distance: 1.999,
            failedQuery: ['tier=gold'],
            failedHeader: [],
            failedBody: [],
          },
        ],
      })

      const section = screen.getByTestId('try-match-near-misses')
      expect(section).toBeInTheDocument()
      expect(within(section).getByText('接近命中的分支')).toBeInTheDocument()
      expect(within(section).getByText('接近分支 A')).toBeInTheDocument()
      expect(within(section).getByText('#2')).toBeInTheDocument()
      expect(screen.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
      expect(screen.getByTestId('try-match-run')).toBeInTheDocument()
      expect(within(section).queryByRole('button', { name: /发送|推荐|运行/ })).not.toBeInTheDocument()
    })

    it('OR body summary containing 组间或 and/or 组内且 is visible', async () => {
      const orSummary = '组间或：最接近的一组仍失败（组内且）$.tier EQ vip'
      await runWithNearMisses({
        nearMisses: [
          {
            endpointId: 'ep-1',
            branchId: 'or-branch',
            branchName: 'OR 分支',
            branchListIndex: 1,
            distance: 2.5,
            failedQuery: [],
            failedHeader: [],
            failedBody: [{ summary: orSummary, type: 'JSON_ASSERT', groupIndex: 0 }],
          },
        ],
      })

      const section = screen.getByTestId('try-match-near-misses')
      expect(section).toHaveTextContent('组间或')
      expect(section).toHaveTextContent('组内且')
      expect(section).toHaveTextContent(orSummary)
    })

    it('empty or omitted nearMisses → section absent', async () => {
      await runWithNearMisses({ nearMisses: [] })
      expect(screen.queryByTestId('try-match-near-misses')).not.toBeInTheDocument()

      cleanup()
      postTryMatch.mockResolvedValue(draftHitResponse())
      renderPanel({ getDraftConfig: draftConfig })
      fillMethodPath('GET', '/api/pay')
      fireEvent.click(screen.getByRole('button', { name: '运行试匹配' }))
      await waitFor(() => {
        expect(screen.getByTestId('try-match-result')).toBeInTheDocument()
      })
      expect(screen.queryByTestId('try-match-near-misses')).not.toBeInTheDocument()
    })

    it('numeric distance not shown in UI', async () => {
      await runWithNearMisses({
        nearMisses: [
          {
            endpointId: 'ep-1',
            branchId: 'dist-branch',
            branchName: '接近分支',
            branchListIndex: 3,
            distance: 1.999,
            failedQuery: ['q=1'],
            failedHeader: ['X-A=*'],
            failedBody: [{ summary: 'body fail', type: 'JSON_EQUAL' }],
          },
        ],
      })

      const section = screen.getByTestId('try-match-near-misses')
      expect(section).not.toHaveTextContent('1.999')
      expect(section).not.toHaveTextContent('距离')
      expect(section).not.toHaveTextContent('得分')
      expect(section).not.toHaveTextContent('匹配分数')
    })
  })

  // Phase 22 — live Modal + secondary CTA (D-11/D-12/D-13, LIVE-01/02)
  describe('Phase 22 live send', () => {
    function liveReadyProps(overrides: TryMatchPanelProps = {}): TryMatchPanelProps {
      return {
        endpointId: 'ep-live',
        formDirty: false,
        defaultMethod: 'GET',
        defaultPath: '/api/pay',
        ...overrides,
      }
    }

    it('locked evaluate title and primary CTA 运行试匹配 unchanged', () => {
      renderPanel(liveReadyProps())

      expect(screen.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
      const primary = screen.getByTestId('try-match-run')
      expect(primary).toHaveTextContent('运行试匹配')
      expect(primary.className).toMatch(/ant-btn-primary/)
      expect(screen.getByRole('button', { name: '运行试匹配' })).toBeInTheDocument()
    })

    it('secondary label 真发到 Mock 面 under try-match-live and not primary-styled', () => {
      renderPanel(liveReadyProps())

      const live = screen.getByTestId('try-match-live')
      expect(live).toHaveTextContent('真发到 Mock 面')
      expect(live).toBeEnabled()
      expect(live.className).toMatch(/ant-btn-dangerous/)
      expect(live.className).not.toMatch(/ant-btn-primary/)
    })

    it('click live opens Modal with three side-effect strings; no postTryMatchLive until OK', async () => {
      postTryMatchLive.mockResolvedValue({
        status: 200,
        contentType: 'application/json',
        bodyPreview: '{"ok":true}',
        durationMs: 12,
        warnings: [],
      })

      renderPanel(liveReadyProps())
      fireEvent.click(screen.getByTestId('try-match-live'))

      const modal = await screen.findByTestId('try-match-live-modal')
      expect(modal).toBeInTheDocument()
      expect(screen.getByText('确认真发到 Mock 面')).toBeInTheDocument()
      expect(screen.getByText('将写入调用日志')).toBeInTheDocument()
      expect(screen.getByText('可能触发延迟 / 超时 / RST / 畸形故障')).toBeInTheDocument()
      expect(screen.getByText('将执行模板或脚本')).toBeInTheDocument()
      expect(screen.getByText(/真发仅使用已保存配置/)).toBeInTheDocument()
      expect(postTryMatchLive).not.toHaveBeenCalled()

      const dialog = screen.getByRole('dialog')
      fireEvent.click(within(dialog).getByRole('button', { name: '确认真发' }))

      await waitFor(() => {
        expect(postTryMatchLive).toHaveBeenCalledTimes(1)
      })
      expect(postTryMatchLive).toHaveBeenCalledWith(
        expect.objectContaining({
          confirm: true,
          sample: expect.objectContaining({ method: 'GET', path: '/api/pay' }),
        }),
      )
    })

    it('Cancel closes Modal without live API', async () => {
      renderPanel(liveReadyProps())
      fireEvent.click(screen.getByTestId('try-match-live'))
      await screen.findByTestId('try-match-live-modal')

      fireEvent.click(screen.getByTestId('try-match-live-cancel'))

      await waitFor(() => {
        expect(screen.queryByTestId('try-match-live-modal')).not.toBeInTheDocument()
      })
      expect(postTryMatchLive).not.toHaveBeenCalled()
    })

    it('formDirty true or missing endpointId disables live CTA', async () => {
      const { unmount } = renderPanel(liveReadyProps({ formDirty: true }))
      expect(screen.getByTestId('try-match-live')).toBeDisabled()
      expect(screen.getByTestId('try-match-run')).toBeEnabled()
      unmount()

      renderPanel({ defaultMethod: 'GET', defaultPath: '/api/pay', formDirty: false })
      expect(screen.getByTestId('try-match-live')).toBeDisabled()
      expect(screen.getByTestId('try-match-run')).toBeEnabled()
    })

    it('in-flight double-submit guard', async () => {
      let resolveLive!: (value: unknown) => void
      postTryMatchLive.mockImplementation(
        () =>
          new Promise((resolve) => {
            resolveLive = resolve
          }),
      )

      renderPanel(liveReadyProps())
      fireEvent.click(screen.getByTestId('try-match-live'))
      await screen.findByTestId('try-match-live-modal')

      fireEvent.click(screen.getByTestId('try-match-live-confirm'))

      await waitFor(() => {
        expect(postTryMatchLive).toHaveBeenCalledTimes(1)
      })

      expect(screen.getByTestId('try-match-live')).toBeDisabled()
      fireEvent.click(screen.getByTestId('try-match-live-confirm'))
      expect(postTryMatchLive).toHaveBeenCalledTimes(1)

      resolveLive({
        status: 200,
        bodyPreview: '{}',
        durationMs: 1,
        warnings: [],
      })

      await waitFor(() => {
        expect(screen.queryByTestId('try-match-live-modal')).not.toBeInTheDocument()
      })
    })

    it('live success shows 已保存配置 · mock 面 result with parity helper; no call-log deep-link (D-06/D-10)', async () => {
      postTryMatchLive.mockResolvedValue({
        status: 200,
        contentType: 'application/json',
        bodyPreview: '{"ok":true}',
        durationMs: 42,
        warnings: ['partial timeout hint'],
      })

      renderPanel(liveReadyProps())
      expect(screen.queryByTestId('try-match-live-result')).not.toBeInTheDocument()

      fireEvent.click(screen.getByTestId('try-match-live'))
      await screen.findByTestId('try-match-live-modal')
      fireEvent.click(screen.getByTestId('try-match-live-confirm'))

      const liveRegion = await screen.findByTestId('try-match-live-result')
      expect(within(liveRegion).getByText('已保存配置 · mock 面')).toBeInTheDocument()
      expect(within(liveRegion).getByText('200')).toBeInTheDocument()
      expect(within(liveRegion).getByText('application/json')).toBeInTheDocument()
      expect(within(liveRegion).getByText(/42/)).toBeInTheDocument()
      expect(within(liveRegion).getByText('{"ok":true}')).toBeInTheDocument()
      expect(within(liveRegion).getByText('partial timeout hint')).toBeInTheDocument()
      expect(
        within(liveRegion).getByText(
          '可与上方试匹配结果的分支对照（已保存配置下应一致）。',
        ),
      ).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: /打开调用日志/ })).not.toBeInTheDocument()
      expect(liveRegion).not.toHaveTextContent('打开调用日志')
    })
  })

  // Phase 24 — multipart sample parts builder (TRY-01 / D-08 / D-10 interim)
  describe('Phase 24 multipart parts', () => {
    const draftConfig = () => ({
      method: 'POST',
      path: '/api/upload',
      priority: 1,
      config: { responses: [{ id: 'm', enabled: true, isDefault: false }] },
    })

    it('Multipart mode evaluate posts parts + Content-Type; 原文 omits parts', async () => {
      postTryMatch.mockResolvedValue(draftHitResponse({ scopeUsed: 'draft' }))

      renderPanel({ getDraftConfig: draftConfig })
      fillMethodPath('POST', '/api/upload')

      expect(screen.getByTestId('try-match-body-mode')).toBeInTheDocument()
      fireEvent.click(screen.getByText('Multipart 部件'))

      await waitFor(() => {
        expect(screen.getByTestId('try-match-parts')).toBeInTheDocument()
      })
      expect(screen.queryByLabelText('Body')).not.toBeInTheDocument()
      expect(screen.getByText('未添加部件 — 点击「添加部件」')).toBeInTheDocument()

      fireEvent.click(screen.getByTestId('try-match-parts-add'))
      fireEvent.change(screen.getByLabelText('部件名'), { target: { value: 'token' } })
      fireEvent.change(screen.getByLabelText('文本值'), { target: { value: 'abc' } })

      await waitFor(() => {
        expect(screen.getByDisplayValue('Content-Type')).toBeInTheDocument()
        expect(screen.getByDisplayValue('multipart/form-data')).toBeInTheDocument()
      })

      fireEvent.click(screen.getByTestId('try-match-run'))

      await waitFor(() => {
        expect(postTryMatch).toHaveBeenCalledTimes(1)
      })

      const multipartCall = postTryMatch.mock.calls[0][0]
      expect(multipartCall.sample.parts).toEqual([
        { name: 'token', file: false, textValue: 'abc' },
      ])
      expect(multipartCall.sample.headers).toEqual(
        expect.objectContaining({ 'Content-Type': 'multipart/form-data' }),
      )
      expect(multipartCall.sample.body).toBeUndefined()

      fireEvent.click(screen.getByText('原文'))
      await waitFor(() => {
        expect(screen.queryByTestId('try-match-parts')).not.toBeInTheDocument()
        expect(screen.getByLabelText('Body')).toBeInTheDocument()
      })

      fireEvent.change(screen.getByLabelText('Body'), { target: { value: '{"ok":true}' } })
      fireEvent.click(screen.getByTestId('try-match-run'))

      await waitFor(() => {
        expect(postTryMatch).toHaveBeenCalledTimes(2)
      })

      const rawCall = postTryMatch.mock.calls[1][0]
      expect(rawCall.sample.parts).toBeUndefined()
      expect(rawCall.sample.body).toBe('{"ok":true}')
    })

    it('live CTA enabled with named parts when saved + clean (multipart live supported)', async () => {
      renderPanel({
        endpointId: 'ep-live',
        formDirty: false,
        defaultMethod: 'POST',
        defaultPath: '/api/upload',
      })

      expect(screen.getByTestId('try-match-live')).toBeEnabled()
      expect(screen.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
      expect(screen.getByRole('button', { name: '运行试匹配' })).toBeInTheDocument()
      expect(screen.getByRole('button', { name: '真发到 Mock 面' })).toBeInTheDocument()

      fireEvent.click(screen.getByText('Multipart 部件'))
      await waitFor(() => {
        expect(screen.getByTestId('try-match-parts-add')).toBeInTheDocument()
      })
      fireEvent.click(screen.getByTestId('try-match-parts-add'))
      fireEvent.change(screen.getByLabelText('部件名'), { target: { value: 'file1' } })

      await waitFor(() => {
        expect(screen.getByTestId('try-match-live')).toBeEnabled()
      })

      fireEvent.click(screen.getByTestId('try-match-live'))
      await waitFor(() => {
        expect(screen.getByRole('dialog')).toBeInTheDocument()
      })
      const dialog = screen.getByRole('dialog')
      expect(within(dialog).getByText('确认真发到 Mock 面')).toBeInTheDocument()
      expect(within(dialog).getByText(/真发仅使用已保存配置/)).toBeInTheDocument()

      expect(screen.queryByText('Multipart 样本暂不支持真发；请先运行试匹配，或改用原文 Body')).not.toBeInTheDocument()
      expect(screen.queryByTestId('NearMissSection')).not.toBeInTheDocument()
    })

    it('live CTA still gated by endpointId / formDirty when parts present', async () => {
      renderPanel({
        endpointId: undefined,
        formDirty: false,
        defaultMethod: 'POST',
        defaultPath: '/api/upload',
      })

      fireEvent.click(screen.getByText('Multipart 部件'))
      await waitFor(() => {
        expect(screen.getByTestId('try-match-parts-add')).toBeInTheDocument()
      })
      fireEvent.click(screen.getByTestId('try-match-parts-add'))
      fireEvent.change(screen.getByLabelText('部件名'), { target: { value: 'file1' } })

      await waitFor(() => {
        expect(screen.getByTestId('try-match-live')).toBeDisabled()
      })
      const liveWrap = screen.getByTestId('try-match-live').parentElement
      fireEvent.mouseEnter(liveWrap!)
      await waitFor(() => {
        expect(screen.getByText('请先保存接口后再真发（仅已保存配置）')).toBeInTheDocument()
      })
    })

    it('keeps near-miss section inline under try-match-near-misses (no extract)', async () => {
      postTryMatch.mockResolvedValue(
        draftHitResponse({
          nearMisses: [
            {
              endpointId: 'ep-1',
              branchId: 'runner',
              branchName: '接近',
              branchListIndex: 1,
              distance: 2,
              failedQuery: [],
              failedHeader: [],
              failedBody: [{ summary: 'multipart.token 不存在', type: 'MULTIPART_FIELDS' }],
            },
          ],
        }),
      )

      renderPanel({ getDraftConfig: draftConfig })
      fillMethodPath('POST', '/api/upload')
      fireEvent.click(screen.getByTestId('try-match-run'))

      await waitFor(() => {
        expect(screen.getByTestId('try-match-near-misses')).toBeInTheDocument()
      })
      expect(screen.getByText('接近命中的分支')).toBeInTheDocument()
      expect(screen.getByText('multipart.token 不存在')).toBeInTheDocument()
    })
  })
})
