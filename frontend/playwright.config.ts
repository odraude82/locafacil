import { defineConfig, devices } from '@playwright/test';

/**
 * Testes de tela (E2E). Sobem backend e frontend sozinhos se ainda não estiverem rodando;
 * o Postgres e o Mailpit precisam estar no ar (`docker compose up -d`) e o backend precisa da
 * CPF_ENCRYPTION_KEY (backend/.env em desenvolvimento).
 */
export default defineConfig({
  testDir: './e2e',
  testMatch: '**/*.e2e.ts',
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: process.env['CI'] ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: 'http://localhost:4200',
    locale: 'pt-BR',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      command: './mvnw -q spring-boot:run',
      cwd: '../backend',
      // O mesmo código de e2e/support.ts (spec 013). Backend já no ar precisa usar este também.
      env: { SIGNUP_CODE: process.env['SIGNUP_CODE'] ?? 'convite-dev' },
      // 401 sem sessão conta como "no ar".
      url: 'http://localhost:8080/api/v1/auth/me',
      reuseExistingServer: !process.env['CI'],
      timeout: 240_000,
    },
    {
      command: 'npm start',
      url: 'http://localhost:4200',
      reuseExistingServer: !process.env['CI'],
      timeout: 120_000,
    },
  ],
});
