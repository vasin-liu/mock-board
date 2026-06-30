import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { TemplateBodyEditor } from './TemplateBodyEditor'

vi.mock('@monaco-editor/react', () => ({
  default: ({
    value,
    onChange,
  }: {
    value?: string
    onChange?: (v: string | undefined) => void
  }) => (
    <textarea
      data-testid="monaco-mock"
      aria-label="模板响应体"
      value={value ?? ''}
      onChange={(e) => onChange?.(e.target.value)}
    />
  ),
}))

describe('TemplateBodyEditor', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  it('renders Monaco editor after lazy resolve', async () => {
    render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <TemplateBodyEditor value='{"x":1}' onChange={vi.fn()} />
      </ConfigProvider>,
    )
    await waitFor(() => {
      expect(screen.getByTestId('monaco-mock')).toBeInTheDocument()
    })
    expect(screen.getByTestId('monaco-mock')).toHaveValue('{"x":1}')
  })
})
