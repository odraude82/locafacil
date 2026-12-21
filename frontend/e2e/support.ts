import { randomUUID } from 'node:crypto';

import { Page, expect } from '@playwright/test';

export const PASSWORD = 'senha-segura-123';

/** O mesmo código que o playwright.config.ts passa ao backend (spec 013). */
export const INVITE_CODE = process.env['SIGNUP_CODE'] ?? 'convite-dev';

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
    data: { name, email, password: PASSWORD, inviteCode: INVITE_CODE },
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

/** POST na API com a sessão e o token CSRF da página; devolve o JSON da resposta. */
export async function apiPost<T = { id: number }>(
  page: Page,
  url: string,
  data: unknown,
): Promise<T> {
  const xsrf = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN');
  const response = await page.request.post(url, {
    data,
    headers: { 'X-XSRF-TOKEN': xsrf!.value },
  });
  expect(response.ok(), `${url}: ${await response.text()}`).toBeTruthy();
  return (await response.json()) as T;
}

export function createProperty(page: Page, nickname = 'Apto Centro'): Promise<{ id: number }> {
  return apiPost(page, '/api/v1/properties', {
    nickname,
    type: 'APARTMENT',
    street: 'Rua das Flores',
    number: '120',
    city: 'Campinas',
    state: 'SP',
  });
}

export function createTenant(page: Page, name = 'Carlos Pereira'): Promise<{ id: number }> {
  return apiPost(page, '/api/v1/tenants', { name });
}

/** Cadastra a chave Pix do locador logado (celular). */
export async function setPixKey(page: Page, name = 'Ana Souza'): Promise<void> {
  const xsrf = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN');
  const response = await page.request.put('/api/v1/owners/me', {
    data: { name, pixKeyType: 'PHONE', pixKey: '(11) 98765-4321' },
    headers: { 'X-XSRF-TOKEN': xsrf!.value },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
}

/** Imóvel, inquilino e contrato que começa hoje (a 1ª parcela vence no mês que vem). */
export async function leaseStartingToday(
  page: Page,
  options: { condo?: number; chargeCondo?: boolean } = {},
): Promise<number> {
  const property = await apiPost(page, '/api/v1/properties', {
    nickname: 'Apto Centro',
    type: 'APARTMENT',
    street: 'Rua das Flores',
    number: '120',
    city: 'Campinas',
    state: 'SP',
    condoAmount: options.condo ?? null,
  });
  const tenant = await createTenant(page, 'Carlos Pereira');
  const now = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  const lease = await apiPost(page, '/api/v1/leases', {
    propertyId: property.id,
    tenantId: tenant.id,
    rentAmount: 1500,
    dueDay: 10,
    startDate: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`,
    durationMonths: 30,
    adjustmentIndex: 'IPCA',
    chargeCondo: options.chargeCondo ?? false,
  });
  return lease.id;
}
