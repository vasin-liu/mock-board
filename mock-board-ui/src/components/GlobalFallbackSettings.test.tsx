import { cleanup, render, screen } from '@testing-library/react'
import { App as AntApp, ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as settingsApi from '../api/settings'
import { GlobalFallbackSettings } from './GlobalFallbackSettings'

function renderSettings() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <GlobalFallbackSettings />
      </AntApp>
    </ConfigProvider>,
  )
}

describe('GlobalFallbackSettings', () => {
  afterEach(() => {
    cleanup()
  })

  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('renders form labels in Chinese', async () => {
    vi.spyOn(settingsApi, 'getSettings').mockResolvedValue({
      fallbackStatus: null,
      fallbackBody: null,
      fallbackContentType: null,
      updatedAt: null,
    })
    renderSettings()
    expect(await screen.findByRole('spinbutton', { name: '状态码' })).toBeInTheDocument()
    expect(screen.getByLabelText('Content-Type')).toBeInTheDocument()
    expect(screen.getByLabelText('响应体')).toBeInTheDocument()
  })

  it('loads existing settings into the form', async () => {
    vi.spyOn(settingsApi, 'getSettings').mockResolvedValue({
      fallbackStatus: 503,
      fallbackBody: '{"down":true}',
      fallbackContentType: 'application/json',
      updatedAt: '2026-06-24T10:00:00Z',
    })
    renderSettings()
    expect(await screen.findByDisplayValue('503')).toBeInTheDocument()
    expect(screen.getByDisplayValue('{"down":true}')).toBeInTheDocument()
  })
})
