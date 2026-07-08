import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, describe, expect, it, vi } from 'vitest'

let deferMonacoImport = false

vi.mock('@monaco-editor/react', () => {
  const MonacoMock = ({
    value,
    onChange,
    language,
  }: {
    value?: string
    onChange?: (v: string | undefined) => void
    language?: string
  }) => (
    <textarea
      data-testid="monaco-inner"
      data-language={language}
      aria-label={language === 'javascript' ? '脚本响应体' : '模板响应体'}
      value={value ?? ''}
      onChange={(e) => onChange?.(e.target.value)}
    />
  )

  if (!deferMonacoImport) {
    return { default: MonacoMock }
  }

  return new Promise<{ default: typeof MonacoMock }>((resolve) => {
    setTimeout(() => resolve({ default: MonacoMock }), 80)
  })
})

import { ResponseBodyEditor } from './ResponseBodyEditor'

describe('ResponseBodyEditor', () => {
  afterEach(() => {
    cleanup()
    deferMonacoImport = false
  })

  it('language=javascript sets script-body-editor testid and aria-label 脚本响应体', async () => {
    render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <ResponseBodyEditor language="javascript" value="return 1;" onChange={vi.fn()} />
      </ConfigProvider>,
    )
    await waitFor(() => {
      expect(screen.getByTestId('script-body-editor')).toBeInTheDocument()
    })
    expect(screen.getByTestId('script-body-editor')).toHaveAttribute('aria-label', '脚本响应体')
    expect(screen.getByTestId('monaco-inner')).toHaveAttribute('data-language', 'javascript')
  })

  it('language=handlebars keeps template-body-editor testid', async () => {
    render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <ResponseBodyEditor language="handlebars" value="{{uuid}}" onChange={vi.fn()} />
      </ConfigProvider>,
    )
    await waitFor(() => {
      expect(screen.getByTestId('template-body-editor')).toBeInTheDocument()
    })
    expect(screen.getByTestId('template-body-editor')).toHaveAttribute('aria-label', '模板响应体')
    expect(screen.getByTestId('monaco-inner')).toHaveAttribute('data-language', 'handlebars')
  })

  it('lazy Suspense fallback renders Spin', async () => {
    vi.resetModules()
    deferMonacoImport = true
    const { ResponseBodyEditor: DeferredEditor } = await import('./ResponseBodyEditor')

    render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <DeferredEditor language="javascript" onChange={vi.fn()} />
      </ConfigProvider>,
    )

    expect(screen.getByText('加载编辑器…')).toBeInTheDocument()
    await waitFor(() => {
      expect(screen.getByTestId('script-body-editor')).toBeInTheDocument()
    })
  })
})
