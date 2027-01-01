import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
    plugins: [react()],
    test: {
        environment: 'jsdom',
        setupFiles: './src/test/setup.ts',

        // Run only frontend unit tests, not Playwright E2E tests
        include: ['src/**/*.test.ts', 'src/**/*.test.tsx'],

        // Avoid spawning too many workers
        pool: 'threads',
        maxWorkers: 1,
    },
})