import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import * as logsApi from '../api/logs'
import type { RequestLogEntry } from '../api/logs'
import { CallLogsPage } from './CallLogsPage'

vi.mock('../api/logs', async () => {
  const actual = await vi.importActual<typeof logsApi>('../api/logs')
  return {
    ...actual,
    listLogs: vi.fn(),
    clearLogs: vi.fn(),
    getLog: vi.fn(),
    getLogNearMiss: vi.fn(),
  }
})

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual<typeof endpointsApi>('../api/endpoints')
  return { ...actual, listEndpoints: vi.fn() }
})

const sampleLog: RequestLogEntry = {
  id: 'log-1',
  timestamp: '2026-07-01T10:00:00.000Z',
  method: 'GET',
  normalizedPath: '/users',
  statusCode: 200,
  outcome: 'matched',
  durationMs: 42,
  clientIp: '127.0.0.1',
  endpointId: 'ep-1',
  branchId: 'branch-1',
  attributionSummary: '分支「VIP」命中：query tier=gold',
  attribution: {
    scoringNarrative: '在候选接口中按方法特异性选中',
    pathMatchType: '精确',
    matchedQueryRules: ['tier EXACT gold'],
    defaultBranch: false,
  },
}

function renderPage(initialPath = '/logs') {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <MemoryRouter initialEntries={[initialPath]}>
          <CallLogsPage />
        </MemoryRouter>
      </AntApp>
    </ConfigProvider>,
  )
}

describe('CallLogsPage', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
    vi.restoreAllMocks()
  })

  beforeEach(() => {
    vi.mocked(endpointsApi.listEndpoints).mockResolvedValue([
      {
        id: 'ep-1',
        method: 'GET',
        path: '/users',
        pathType: 'EXACT',
        priority: 5,
        enabled: true,
        config: { responses: [] },
      },
    ])
    vi.mocked(logsApi.listLogs).mockResolvedValue({
      content: [sampleLog],
      totalElements: 1,
      page: 0,
      size: 20,
      retentionLimit: 10_000,
    })
    vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
      nearMisses: [],
      warnings: [],
    })
  })

  it('renders table rows from listLogs response', async () => {
    renderPage()
    expect(await screen.findByText('/users')).toBeInTheDocument()
    expect(screen.getAllByText('正常命中').length).toBeGreaterThan(0)
    expect(screen.getAllByText('200').length).toBeGreaterThan(0)
  })

  it('prefills endpointId filter from URL and passes to listLogs', async () => {
    renderPage('/logs?endpointId=ep-1')
    await screen.findByText('/users')
    await waitFor(() => {
      expect(logsApi.listLogs).toHaveBeenCalledWith(
        expect.objectContaining({ endpointId: 'ep-1', page: 1 }),
      )
    })
  })

  it('sends page 1 to listLogs when filter changes (maps to API page 0)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('/users')
    vi.mocked(logsApi.listLogs).mockClear()

    const statusInput = screen.getByLabelText('状态码')
    await user.click(statusInput)
    await user.keyboard('404')

    await waitFor(() => {
      expect(logsApi.listLogs).toHaveBeenCalledWith(
        expect.objectContaining({ status: 404, page: 1 }),
      )
    })
  })

  it('expand row renders Stage 1 and Stage 2 section titles', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('/users')

    const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
    await user.click(expandButton)

    expect(await screen.findByText('接口匹配（Stage 1）')).toBeInTheDocument()
    expect(screen.getByText('分支匹配（Stage 2）')).toBeInTheDocument()
    expect(screen.getByText('计分说明')).toBeInTheDocument()
    expect(screen.getByText('命中规则')).toBeInTheDocument()
  })

  it('refresh button triggers refetch', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('/users')
    const callsBefore = vi.mocked(logsApi.listLogs).mock.calls.length

    await user.click(screen.getByRole('button', { name: '刷新' }))

    await waitFor(() => {
      expect(vi.mocked(logsApi.listLogs).mock.calls.length).toBeGreaterThan(callsBefore)
    })
  })

  it('does not poll with setInterval in CallLogsPage source', () => {
    expect(
      // Manual refresh only (D-24) — no polling timer in component source
      String(CallLogsPage),
    ).not.toMatch(/setInterval\s*\(/)
  })

  it('double confirm before clearLogs', async () => {
    const user = userEvent.setup()
    vi.mocked(logsApi.clearLogs).mockResolvedValue(undefined)

    renderPage()
    await screen.findByText('/users')
    await user.click(screen.getByRole('button', { name: '清空全部' }))

    await screen.findAllByText('清空全部调用日志？')
    await user.click(await screen.findByRole('button', { name: /继\s*续/ }))
    await screen.findAllByText('再次确认清空')
    const clearButtons = screen.getAllByRole('button', { name: /清空全部/ })
    await user.click(clearButtons[clearButtons.length - 1]!)

    await waitFor(() => {
      expect(logsApi.clearLogs).toHaveBeenCalled()
    })
  })

  it('never renders isolated raw JSON body content in expand panel', async () => {
    const user = userEvent.setup()
    vi.mocked(logsApi.listLogs).mockResolvedValue({
      content: [
        {
          ...sampleLog,
          attributionSummary: 'summary only',
        },
      ],
      totalElements: 1,
      page: 0,
      size: 20,
      retentionLimit: 10_000,
    })
    renderPage()
    await screen.findByText('summary only')
    const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
    await user.click(expandButton)
    expect(screen.queryByText('{"secret":true}')).not.toBeInTheDocument()
  })

  describe('dynamic render failure (09-06)', () => {
    const scriptFailureLog: RequestLogEntry = {
      ...sampleLog,
      statusCode: 500,
      dynamicRenderFailed: true,
      renderFailureKind: 'script',
      renderFailureMessage: 'ReferenceError: x is not defined',
      renderFailureStack: 'at script.js:1:1\nat run (<anonymous>)',
      attributionSummary: '脚本执行失败',
    }

    const templateFailureLog: RequestLogEntry = {
      ...sampleLog,
      id: 'log-tpl-fail',
      dynamicRenderFailed: true,
      renderFailureKind: 'template',
      renderFailureMessage: 'Parse error on line 1',
      attributionSummary: '模板渲染失败',
    }

    it('shows 动态渲染失败 and 脚本 Tag for script failure', async () => {
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [scriptFailureLog],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })
      renderPage()
      await screen.findByText('脚本执行失败')
      expect(screen.getByTestId('log-dynamic-render-failed-tag')).toHaveTextContent(
        '动态渲染失败',
      )
      expect(screen.getByTestId('log-render-failure-kind-script')).toHaveTextContent('脚本')
    })

    it('expand panel shows 失败原因 with renderFailureMessage', async () => {
      const user = userEvent.setup()
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [scriptFailureLog],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })
      renderPage()
      await screen.findByText('脚本执行失败')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)

      expect(await screen.findByText('失败类型')).toBeInTheDocument()
      expect(screen.getByText('失败原因')).toBeInTheDocument()
      expect(screen.getByTestId('log-render-failure-message')).toHaveTextContent(
        'ReferenceError: x is not defined',
      )
    })

    it('stack toggle reveals renderFailureStack when present', async () => {
      const user = userEvent.setup()
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [scriptFailureLog],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })
      renderPage()
      await screen.findByText('脚本执行失败')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)

      await user.click(screen.getByTestId('log-render-failure-stack-toggle'))
      expect(await screen.findByTestId('log-render-failure-stack')).toHaveTextContent(
        'at script.js:1:1',
      )
    })

    it('template kind shows 模板 failure label in summary', async () => {
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [templateFailureLog],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })
      renderPage()
      await screen.findByText('模板渲染失败')
      expect(screen.getByTestId('log-dynamic-render-failed-tag')).toBeInTheDocument()
      const templateTags = screen.getAllByText('模板')
      const kindTag = templateTags.find((el) => el.closest('[data-testid]') === null)
      expect(kindTag?.closest('.ant-tag-geekblue, .ant-tag-blue')).toBeTruthy()
    })
  })

  // Phase 20 — Call Logs expand 请求快照 (D-15, D-07, SNAP-01)
  describe('Phase 20 request snapshot expand', () => {
    const snapshotListRow: RequestLogEntry = {
      ...sampleLog,
      id: 'log-snap-1',
      requestSnapshotPresent: true,
      requestSnapshotTruncated: true,
      requestBodyTruncated: false,
      seedCompleteness: 'body_partial',
    }

    const snapshotDetail: RequestLogEntry = {
      ...snapshotListRow,
      requestQuery: { tier: ['gold'] },
      requestHeaders: {
        'Content-Type': 'application/json',
        Authorization: '[REDACTED]',
      },
      requestBodyText: '{"userId":1,"note":"partial…"}',
      requestSnapshotTruncated: true,
    }

    beforeEach(() => {
      vi.mocked(logsApi.getLog).mockResolvedValue(snapshotDetail)
    })

    it('expand with requestSnapshotPresent fetches getLog and shows 已截断 Tag', async () => {
      const user = userEvent.setup()
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [snapshotListRow],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })

      renderPage()
      await screen.findByText('/users')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)

      await waitFor(() => {
        expect(logsApi.getLog).toHaveBeenCalledWith('log-snap-1')
      })

      expect(await screen.findByTestId('log-request-snapshot')).toBeInTheDocument()
      expect(screen.getByText('请求快照')).toBeInTheDocument()
      expect(screen.getByTestId('log-snapshot-truncated-tag')).toHaveTextContent('已截断')
      expect(screen.getByTestId('log-request-snapshot-body')).toHaveTextContent(
        '{"userId":1,"note":"partial…"}',
      )
      expect(screen.getByTestId('log-request-snapshot')).toHaveTextContent('[REDACTED]')
      // D-07: match-buffer field stays 请求体超限 — not overloaded with 已截断
      expect(screen.getByText('请求体超限')).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: /用此日志填充试匹配/ })).not.toBeInTheDocument()
    })

    it('absent snapshot omits 请求快照 section on expand', async () => {
      const user = userEvent.setup()
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [
          {
            ...sampleLog,
            requestSnapshotPresent: false,
            requestSnapshotTruncated: false,
            requestBodyTruncated: true,
          },
        ],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })

      renderPage()
      await screen.findByText('/users')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)

      expect(await screen.findByText('请求信息')).toBeInTheDocument()
      expect(logsApi.getLog).not.toHaveBeenCalled()
      expect(screen.queryByTestId('log-request-snapshot')).not.toBeInTheDocument()
      expect(screen.queryByText('请求快照')).not.toBeInTheDocument()
      expect(screen.queryByTestId('log-snapshot-truncated-tag')).not.toBeInTheDocument()
      expect(screen.queryByText('已截断')).not.toBeInTheDocument()
      // Match-buffer truncation still shown under 请求信息 (D-07)
      expect(screen.getByText('请求体超限')).toBeInTheDocument()
    })

    it('detail load error shows retry message without false truncation Tag', async () => {
      const user = userEvent.setup()
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [snapshotListRow],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })
      vi.mocked(logsApi.getLog).mockRejectedValue(new Error('getLog failed: 500'))

      renderPage()
      await screen.findByText('/users')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)

      expect(
        await screen.findByText('快照详情加载失败，请收起后重试'),
      ).toBeInTheDocument()
      expect(screen.queryByTestId('log-request-snapshot-body')).not.toBeInTheDocument()
    })
  })

  // Phase 25 — Call Logs expand near-miss diagnose + honesty (LOGN-01/02/03)
  describe('Phase 25 call-log near-miss expand', () => {
    const nearMissCandidate = {
      endpointId: 'ep-1',
      branchId: 'branch-runner-up',
      branchName: '接近分支',
      branchListIndex: 2,
      distance: 3,
      failedQuery: ['tier EXACT gold'],
      failedHeader: [] as string[],
      failedBody: [] as { summary?: string }[],
    }

    async function expandFirstRow() {
      const user = userEvent.setup()
      renderPage()
      await screen.findByText('/users')
      const expandButton = document.querySelector('.ant-table-row-expand-icon') as HTMLElement
      await user.click(expandButton)
      return user
    }

    it('expand always calls getLogNearMiss even when requestSnapshotPresent=false', async () => {
      vi.mocked(logsApi.listLogs).mockResolvedValue({
        content: [
          {
            ...sampleLog,
            requestSnapshotPresent: false,
          },
        ],
        totalElements: 1,
        page: 0,
        size: 20,
        retentionLimit: 10_000,
      })

      await expandFirstRow()

      await waitFor(() => {
        expect(logsApi.getLogNearMiss).toHaveBeenCalledWith('log-1')
      })
      expect(logsApi.getLog).not.toHaveBeenCalled()
    })

    it('candidates mount NearMissSection under log-near-misses with title 接近命中的分支', async () => {
      vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
        nearMisses: [nearMissCandidate],
        warnings: [],
      })

      await expandFirstRow()

      expect(await screen.findByTestId('log-near-misses')).toBeInTheDocument()
      expect(screen.getByText('接近命中的分支')).toBeInTheDocument()
      expect(screen.getByText('接近分支')).toBeInTheDocument()
      expect(screen.getByTestId('log-near-miss-config-drift')).toHaveTextContent(
        '接近命中按当前接口配置重新计算；日志中的历史命中分支不变。',
      )
    })

    it.each([
      {
        label: 'absent',
        warnings: [
          '该调用未保存完整请求快照（快照默认关闭或缺失）。\n接近命中仅基于方法/路径等可用维度，不能视为完整 Body 诊断。',
        ],
      },
      {
        label: 'truncated',
        warnings: [
          '请求快照 Body 已截断。\n接近命中勿视为完整 Body 诊断；可用维度仍会尽力展示。',
        ],
      },
      {
        label: 'multipart-opaque',
        warnings: [
          'multipart 快照仅为摘要（或含文件部件/溢出）。\nBody 字段诊断可能不完整，请勿当作完整断言结果。',
        ],
      },
    ])('honesty triad — $label warnings show log-near-miss-honesty', async ({ warnings }) => {
      vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
        nearMisses: [nearMissCandidate],
        warnings,
      })

      await expandFirstRow()

      const alert = await screen.findByTestId('log-near-miss-honesty')
      expect(alert).toHaveTextContent('接近命中诊断不完整')
      expect(alert).toHaveTextContent(warnings[0]!.split('\n')[0]!)
      // May coexist with List
      expect(screen.getByTestId('log-near-misses')).toBeInTheDocument()
    })

    it('empty nearMisses + warnings → Alert alone, no empty List chrome', async () => {
      vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
        nearMisses: [],
        warnings: [
          '该调用未保存完整请求快照（快照默认关闭或缺失）。\n接近命中仅基于方法/路径等可用维度，不能视为完整 Body 诊断。',
        ],
      })

      await expandFirstRow()

      expect(await screen.findByTestId('log-near-miss-honesty')).toBeInTheDocument()
      expect(screen.queryByTestId('log-near-misses')).not.toBeInTheDocument()
      expect(screen.queryByText('接近命中的分支')).not.toBeInTheDocument()
      expect(screen.queryByText('暂无接近命中')).not.toBeInTheDocument()
    })

    it('empty nearMisses + empty warnings → neither Alert nor section', async () => {
      vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
        nearMisses: [],
        warnings: [],
      })

      await expandFirstRow()

      await waitFor(() => {
        expect(logsApi.getLogNearMiss).toHaveBeenCalled()
      })
      expect(await screen.findByTestId('log-near-miss-config-drift')).toBeInTheDocument()
      expect(screen.queryByTestId('log-near-miss-honesty')).not.toBeInTheDocument()
      expect(screen.queryByTestId('log-near-misses')).not.toBeInTheDocument()
      expect(screen.queryByText('接近命中的分支')).not.toBeInTheDocument()
    })

    it('does not show distance in expand near-miss DOM', async () => {
      vi.mocked(logsApi.getLogNearMiss).mockResolvedValue({
        nearMisses: [nearMissCandidate],
        warnings: [],
      })

      await expandFirstRow()

      const section = await screen.findByTestId('log-near-misses')
      expect(section).not.toHaveTextContent('distance')
      expect(section).not.toHaveTextContent('距离')
      expect(section).not.toHaveTextContent('得分')
      expect(section.textContent).not.toMatch(/\b3\b/)
    })
  })
})
