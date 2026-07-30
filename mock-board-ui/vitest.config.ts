import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}'],
    setupFiles: ['./src/test-setup.ts'],
    testTimeout: 30_000,
    fileParallelism: false,
    // Keep one worker; longer teardown avoids handoff timeout after heavy drawers.
    pool: 'threads',
    maxWorkers: 1,
    teardownTimeout: 120_000,
    hookTimeout: 60_000,
  },
})
