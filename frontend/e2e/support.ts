import { randomUUID } from 'node:crypto';

import { Page, expect } from '@playwright/test';

export const PASSWORD = 'senha-segura-123';

export function uniqueEmail(): string {
  return `e2e-${randomUUID()}@exemplo.com`;
}

/**
 * Cria um locador pela API e deixa a página logada (a sessão é o cookie do contexto).
 * Use nos testes que não são sobre o cadastro em si: é mais rápido que preencher a tela.
 */
export async function signedInOwner(page: Page, name = 'Ana Souza'): Promise<{ email: string }> {
  const email = uniqueEmail();
  await page.request.get('/api/v1/auth/me');
  const xsrf = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN');
  expect(xsrf, 'cookie XSRF-TOKEN').toBeDefined();
  const response = await page.request.post('/api/v1/auth/signup', {
    data: { name, email, password: PASSWORD },
    headers: { 'X-XSRF-TOKEN': xsrf!.value },
  });
  expect(response.status()).toBe(201);
  return { email };
}

/** Escolhe uma opção num mat-select pelo rótulo do campo. */
export async function pick(page: Page, label: string, option: string): Promise<void> {
  await page.getByLabel(label).click();
  await page.getByRole('option', { name: option, exact: true }).click();
}
