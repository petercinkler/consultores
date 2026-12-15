import { defineConfig, devices } from '@playwright/test';

/**
 * Browser tests against a running stack: `docker compose up` (the default, http://localhost:8080,
 * both languages under /es and /en) or any other URL in E2E_BASE_URL.
 */
export default defineConfig({
  testDir: './e2e',
  // One worker: the invoicing test changes data the page checks also read.
  workers: 1,
  fullyParallel: false,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: process.env['CI'] ? [['list'], ['html', { open: 'never' }]] : 'list',
  timeout: 60_000,
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:8080',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'es',
      use: { ...devices['Desktop Chrome'], locale: 'es-CL' },
      metadata: { prefix: '/es' },
    },
    {
      name: 'en',
      use: { ...devices['Desktop Chrome'], locale: 'en-US' },
      metadata: { prefix: '/en' },
    },
  ],
});
