import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { TryMatchResponse } from '../api/tryMatch'
import { TryMatchPanel, type TryMatchPanelProps } from './TryMatchPanel'

const postTryMatch = vi.hoisted(() => vi.fn())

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

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  postTryMatch.mockReset()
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
})
