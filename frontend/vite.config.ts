
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],

  test: {
    // Only run Vitest unit tests, never Playwright E2E tests.
    include: ['src/**/*.test.{ts,tsx}'],

    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',

    // Run one test file at a time to avoid memory exhaustion.
    fileParallelism: false,

    coverage: {
      provider: 'v8',
      reporter: ['text', 'lcov', 'html'],
      reportsDirectory: './coverage',

      include: ['src/**/*.{ts,tsx}'],

      exclude: [
        'src/**/*.test.ts',
        'src/**/*.test.tsx',
        'src/test/**',
        'src/**/*.d.ts',
      ],
    },
  },
})
