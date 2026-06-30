import { defineConfig, devices } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const repoRoot = path.resolve(__dirname, '..')

/** Dedicated ports so E2E never reuses a stale dev server on 8080/8081. */
const serverPort = process.env.SERVER_PORT ?? '18080'
const mockPort = process.env.MOCK_PORT ?? '18081'
const adminBase = `http://127.0.0.1:${serverPort}`

const reuseServer = !process.env.CI

/**
 * E2E uses Spring Boot on dedicated ports (serves built SPA + /api).
 * Run `npm run build` before E2E so static assets in ../src/main/resources/static are current.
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
    baseURL: process.env.PLAYWRIGHT_BASE_URL ?? adminBase,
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
      command:
        process.platform === 'win32'
          ? 'pwsh -NoProfile -File .\\build.ps1 -q spring-boot:run'
          : 'mvn -q spring-boot:run',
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
  ],
})
