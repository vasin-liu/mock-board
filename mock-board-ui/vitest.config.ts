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
    // Vitest 4: maxWorkers:1 + isolate:false ≈ former singleThread — avoids
    // worker handoff timeouts after heavy EndpointDrawer imports on this host.
    pool: 'threads',
    maxWorkers: 1,
    isolate: false,
  },
})
