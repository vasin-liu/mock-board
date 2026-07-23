/**
 * ConfigMigrationPage Vitest — D-09 confirm「替换」green in 11-08;
 * remaining Wave 0 stubs stay skipped for 11-09.
 */
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import * as imexApi from '../api/imex'
import { ConfigMigrationPage } from './ConfigMigrationPage'

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual<typeof endpointsApi>('../api/endpoints')
  return { ...actual, listEndpoints: vi.fn() }
})

vi.mock('../api/imex', async () => {
  const actual = await vi.importActual<typeof imexApi>('../api/imex')
  return {
    ...actual,
    exportConfig: vi.fn(),
    previewImport: vi.fn(),
    commitImport: vi.fn(),
    downloadJson: vi.fn(),
  }
})

function renderPage() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <MemoryRouter initialEntries={['/migration']}>
          <ConfigMigrationPage />
        </MemoryRouter>
      </AntApp>
    </ConfigProvider>,
  )
}

describe('ConfigMigrationPage', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  beforeEach(() => {
    vi.mocked(endpointsApi.listEndpoints).mockResolvedValue([
      {
        id: 'ep-1',
        method: 'GET',
        path: '/demo',
        pathType: 'EXACT',
        priority: 0,
        enabled: true,
        config: { responses: [] },
      },
    ])
    vi.mocked(imexApi.previewImport).mockResolvedValue({
      ok: true,
      preview: {
        conflicts: [],
        localEndpointCount: 1,
        conflictCount: 0,
      },
    })
    vi.mocked(imexApi.commitImport).mockResolvedValue({
      ok: true,
      result: {
        created: 1,
        overwritten: 0,
        skipped: 0,
        createdFromConflict: 0,
        settingsImported: true,
      },
    })
    vi.mocked(imexApi.exportConfig).mockResolvedValue({
      ok: true,
      document: { schemaVersion: 1, endpoints: [] },
    })
  })

  it('requires confirm word 替换 before REPLACE strategy submit (D-09)', async () => {
    const user = userEvent.setup()
    renderPage()

    await screen.findByText('导出')

    await user.click(screen.getByRole('radio', { name: '全量替换' }))
    await user.click(screen.getByRole('tab', { name: '粘贴 JSON' }))

    const paste = screen.getByLabelText('配置 JSON')
    await user.clear(paste)
    await user.type(
      paste,
      '{"schemaVersion":1,"endpoints":[{"method":"GET","path":"/x","config":{"responses":[]}}]}',
    )

    await user.click(screen.getByRole('button', { name: '预览导入' }))
    await waitFor(() => {
      expect(imexApi.previewImport).toHaveBeenCalled()
    })

    await user.click(screen.getByRole('button', { name: '确认替换' }))

    const confirmInput = await screen.findByLabelText('确认词')
    const okButton = screen.getByRole('button', { name: '确认替换' })
    // Modal OK shares label with page CTA — prefer the one inside dialog
    const dialog = screen.getByRole('dialog')
    const modalOk = dialog.querySelector('button.ant-btn-primary') as HTMLButtonElement
    expect(modalOk).toBeTruthy()
    expect(modalOk).toBeDisabled()

    await user.type(confirmInput, '替换x')
    expect(modalOk).toBeDisabled()

    await user.clear(confirmInput)
    await user.type(confirmInput, '替换')
    await waitFor(() => {
      expect(modalOk).not.toBeDisabled()
    })
  })
})

describe.skip('ConfigMigrationPage — deferred to 11-09', () => {
  it('renders Tabs for export and import flows', () => {
    // 11-08: unskip — Export / Import tabs present
  })

  it('exposes MERGE and REPLACE strategy radios', () => {
    // 11-08: unskip — strategy radios selectable
  })

  it('shows success summary with created/overwritten/skipped counts', () => {
    // 11-09: unskip — success summary after import
  })

  it('shows ProblemDetail Alert on validation failure', () => {
    // 11-09: unskip — ProblemDetail Alert for IMEX_VALIDATION
  })

  it('blocks export-selected when selection is empty', () => {
    // 11-09: unskip — export-selected empty guard
  })
})
