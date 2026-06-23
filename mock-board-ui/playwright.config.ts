import { defineConfig, devices } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const repoRoot = path.resolve(__dirname, '..')

/** Dedicated ports so E2E never reuses a stale dev server on 8080/8081. */
const serverPort = process.env.SERVER_PORT ?? '18080'
const mockPort = process.env.MOCK_PORT ?? '18081'
const adminBase = `http://127.0.0.1:${serverPort}`
const vitePort = process.env.VITE_PORT ?? '15173'

const reuseServer = !process.env.CI

/**
 * Phase 2 capstone E2E: admin SPA (Vite dev + /api proxy) + backend on dedicated ports.
 * Locally reuses an already-running dev stack on 18080 (from scripts/start-dev.ps1).
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 2 : 0,
  workers: 1,
  timeout: 90_000,
  reporter: 'list',
  use: {
    baseURL: process.env.PLAYWRIGHT_BASE_URL ?? `http://127.0.0.1:${vitePort}`,
    trace: 'on-first-retry',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: [
    {
      command: process.platform === 'win32' ? 'mvn.cmd -q spring-boot:run' : 'mvn -q spring-boot:run',
      cwd: repoRoot,
      url: `${adminBase}/api/endpoints`,
      reuseExistingServer: reuseServer,
      timeout: 180_000,
      env: {
        ...process.env,
        SERVER_PORT: serverPort,
        MOCK_PORT: mockPort,
      },
    },
    {
      command: `npm run dev -- --host 127.0.0.1 --port ${vitePort}`,
      cwd: __dirname,
      url: `http://127.0.0.1:${vitePort}`,
      reuseExistingServer: reuseServer,
      timeout: 60_000,
      env: {
        ...process.env,
        VITE_API_PROXY: adminBase,
      },
    },
  ],
})
