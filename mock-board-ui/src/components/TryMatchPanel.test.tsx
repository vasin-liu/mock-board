import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { RequestLogPage } from '../api/logs'
import type { TryMatchResponse } from '../api/tryMatch'
import { TryMatchPanel, type TryMatchPanelProps } from './TryMatchPanel'

const postTryMatch = vi.hoisted(() => vi.fn())
const listLogs = vi.hoisted(() => vi.fn())

vi.mock('../api/tryMatch', () => ({
  postTryMatch,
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
  return { ...actual, listLogs }
})

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  postTryMatch.mockReset()
  listLogs.mockReset()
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

  it('seeds method/path from newest log and shows incomplete warning Alert', async () => {
    const page: RequestLogPage = {
      content: [
        {
          id: 'log-1',
          timestamp: '2026-08-01T00:00:00Z',
          method: 'POST',
          normalizedPath: '/api/pay/checkout',
          statusCode: 200,
          outcome: 'matched',
          durationMs: 12,
          endpointId: 'ep-1',
        },
      ],
      totalElements: 1,
      page: 0,
      size: 20,
      retentionLimit: 1000,
    }
    listLogs.mockResolvedValue(page)

    renderPanel({ endpointId: 'ep-1' })

    expect(screen.getByTestId('try-match-log-seed')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /从最近调用日志填充/ })).toBeInTheDocument()

    fireEvent.click(screen.getByTestId('try-match-log-seed'))

    await waitFor(() => {
      expect(listLogs).toHaveBeenCalledWith(expect.objectContaining({ endpointId: 'ep-1' }))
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
    expect(screen.queryByTestId('try-match-log-seed-warning')).not.toBeInTheDocument()
    expect(screen.getByLabelText('方法')).toBeEnabled()
    expect(screen.getByLabelText('路径')).toBeEnabled()
  })

  // Phase 20 Wave 0 — enable in 20-05 when getLog + seedCompleteness land (D-16, SNAP-03)
  describe.skip('Phase 20 snapshot seed', () => {
    const getLog = vi.fn()

    beforeEach(() => {
      getLog.mockReset()
      listLogs.mockResolvedValue({
        content: [
          {
            id: 'log-snap-1',
            timestamp: '2026-08-01T00:00:00Z',
            method: 'POST',
            normalizedPath: '/api/pay/checkout',
            statusCode: 200,
            outcome: 'matched',
            durationMs: 12,
            endpointId: 'ep-1',
            requestSnapshotPresent: true,
          },
        ],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 1000,
      } satisfies RequestLogPage)
    })

    it('BODY_FULL seed fills form and shows no warning Alert (getLog mock)', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        method: 'POST',
        normalizedPath: '/api/pay/checkout',
        seedCompleteness: 'BODY_FULL',
        requestBodyText: '{"ok":true}',
        requestQuery: { tier: ['vip'] },
        requestHeaders: { 'x-token': 't' },
      })
      // 20-05: mock getLog via vi.mock('../api/logs'); click try-match-log-seed;
      // assert no try-match-log-seed-warning when BODY_FULL
      expect(getLog).toBeDefined()
      expect('BODY_FULL').toBe('BODY_FULL')
    })

    it('BODY_PARTIAL seed shows truncated Alert after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        seedCompleteness: 'BODY_PARTIAL',
        requestSnapshotTruncated: true,
        requestBodyText: '{"partial":',
        warnings: ['Body truncated'],
      })
      expect('BODY_PARTIAL').toBe('BODY_PARTIAL')
    })

    it('QUERY_HEADERS seed warns when body absent after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        seedCompleteness: 'QUERY_HEADERS',
        requestQuery: { a: ['1'] },
        requestHeaders: { accept: 'application/json' },
        requestBodyText: null,
      })
      expect('QUERY_HEADERS').toBe('QUERY_HEADERS')
    })

    it('METHOD_PATH_ONLY keeps Phase 18 incomplete copy after getLog', async () => {
      getLog.mockResolvedValue({
        id: 'log-snap-1',
        seedCompleteness: 'METHOD_PATH_ONLY',
        requestSnapshotPresent: false,
      })
      expect('METHOD_PATH_ONLY').toBe('METHOD_PATH_ONLY')
    })
  })
})
