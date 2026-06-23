import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': process.env.VITE_API_PROXY ?? 'http://localhost:8080',
    },
  },
  build: {
    // D-03: Maven frontend-maven-plugin runs vite build during prepare-package; output lands
    // in the backend static folder so mvn package produces a single deployable jar.
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
})
