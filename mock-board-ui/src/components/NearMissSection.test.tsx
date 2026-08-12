import { cleanup, render, screen, within } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import type { NearMissCandidate } from '../api/tryMatch'
import { NearMissSection } from './NearMissSection'

afterEach(() => {
  cleanup()
})

function renderSection(
  nearMisses: NearMissCandidate[],
  props: { 'data-testid'?: string } = {},
) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }} wave={{ disabled: true }}>
      <NearMissSection nearMisses={nearMisses} {...props} />
    </ConfigProvider>,
  )
}

const fixtureCandidate: NearMissCandidate = {
  endpointId: 'ep-1',
  branchId: 'runner-up',
  branchName: '接近分支 A',
  branchListIndex: 2,
  distance: 1.999,
  failedQuery: ['tier=gold'],
  failedHeader: [],
  failedBody: [],
}

describe('NearMissSection', () => {
  it('fixture candidates → title + branch under root testid', () => {
    renderSection([fixtureCandidate])

    const section = screen.getByTestId('try-match-near-misses')
    expect(section).toBeInTheDocument()
    expect(within(section).getByText('接近命中的分支')).toBeInTheDocument()
    expect(within(section).getByText('接近分支 A')).toBeInTheDocument()
    expect(within(section).getByText('#2')).toBeInTheDocument()
    expect(within(section).getByText('tier=gold')).toBeInTheDocument()
  })

  it('empty nearMisses → section absent', () => {
    renderSection([])
    expect(screen.queryByTestId('try-match-near-misses')).not.toBeInTheDocument()
    expect(screen.queryByText('接近命中的分支')).not.toBeInTheDocument()
  })

  it('hides distance / 距离 / 得分', () => {
    renderSection([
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
    ])

    const section = screen.getByTestId('try-match-near-misses')
    expect(section).not.toHaveTextContent('1.999')
    expect(section).not.toHaveTextContent('距离')
    expect(section).not.toHaveTextContent('得分')
    expect(section).not.toHaveTextContent('匹配分数')
  })

  it('accepts custom data-testid for CallLogs mount', () => {
    renderSection([fixtureCandidate], { 'data-testid': 'log-near-misses' })
    expect(screen.getByTestId('log-near-misses')).toBeInTheDocument()
    expect(screen.queryByTestId('try-match-near-misses')).not.toBeInTheDocument()
  })

  it('OR body summary containing 组间或 and/or 组内且 is visible', () => {
    const orSummary = '组间或：最接近的一组仍失败（组内且）$.tier EQ vip'
    renderSection([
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
    ])

    const section = screen.getByTestId('try-match-near-misses')
    expect(section).toHaveTextContent('组间或')
    expect(section).toHaveTextContent('组内且')
    expect(section).toHaveTextContent(orSummary)
  })
})
