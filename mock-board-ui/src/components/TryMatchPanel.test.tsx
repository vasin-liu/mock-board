import { cleanup, render, screen } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import { TryMatchPanel } from './TryMatchPanel'

afterEach(() => {
  cleanup()
})

function renderPanel() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <TryMatchPanel />
    </ConfigProvider>,
  )
}

describe('TryMatchPanel', () => {
  it('exposes try-match-panel, locked title, 即将提供, and disabled run button', () => {
    renderPanel()

    expect(screen.getByTestId('try-match-panel')).toBeInTheDocument()
    expect(screen.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
    expect(screen.getByText(/即将提供/)).toBeInTheDocument()

    const runButton = screen.getByRole('button', { name: '运行试匹配' })
    expect(runButton).toBeDisabled()
  })
})
