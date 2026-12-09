import { expect, test } from '@playwright/test';

import { apiPost, createTenant, signedInOwner } from './support';

const MONTHS = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];

/** Contrato que começa hoje: a primeira parcela é a deste mês e vence no mês que vem. */
async function leaseStartingToday(
  page: Parameters<typeof signedInOwner>[0],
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
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(
    now.getDate(),
  ).padStart(2, '0')}`;
  const lease = await apiPost(page, '/api/v1/leases', {
    propertyId: property.id,
    tenantId: tenant.id,
    rentAmount: 1500,
    dueDay: 10,
    startDate: today,
    durationMonths: 30,
    adjustmentIndex: 'IPCA',
    chargeCondo: options.chargeCondo ?? false,
  });
  return lease.id;
}

test.describe('Parcelas (spec 005)', () => {
  test('CA-005.15: abre as parcelas do contrato pela lista', async ({ page }) => {
    await signedInOwner(page);
    await leaseStartingToday(page);
    await page.goto('/contratos');

    await page.getByRole('link', { name: 'Parcelas' }).click();

    await expect(page).toHaveURL(/\/contratos\/\d+\/parcelas$/);
    await expect(page.getByRole('heading', { name: 'Parcelas' })).toBeVisible();
    await expect(page.getByText('Apto Centro · Carlos Pereira')).toBeVisible();
    const items = page.getByRole('listitem');
    await expect(items).toHaveCount(11);
    const now = new Date();
    const first = items.first();
    await expect(first).toContainText(`${MONTHS[now.getMonth()]}/${now.getFullYear()}`);
    await expect(first).toContainText('R$ 1.500,00');
    await expect(first).toContainText('A vencer');
    await expect(page.getByText('Mostrando os próximos 12 meses.')).toBeVisible();
  });

  test('CA-005.16: parcela em atraso em destaque e cancelada identificada', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    const base = {
      periodStart: '2026-11-01',
      periodEnd: '2026-11-30',
      rentAmount: 1500,
      condoAmount: 0,
      iptuAmount: 0,
      amount: 1500,
    };
    await page.route(`**/api/v1/leases/${leaseId}/charges`, (route) =>
      route.fulfill({
        json: [
          {
            ...base,
            id: 1,
            referenceMonth: '2026-10-01',
            dueDate: '2026-11-05',
            status: 'PAID',
            overdue: false,
          },
          {
            ...base,
            id: 2,
            referenceMonth: '2026-11-01',
            dueDate: '2026-12-05',
            status: 'PENDING',
            overdue: true,
          },
          {
            ...base,
            id: 3,
            referenceMonth: '2026-12-01',
            dueDate: '2027-01-05',
            status: 'CANCELED',
            overdue: false,
          },
        ],
      }),
    );
    await page.goto(`/contratos/${leaseId}/parcelas`);

    const overdue = page.getByRole('listitem').filter({ hasText: 'nov/2026' });
    await expect(overdue).toContainText('Em atraso');
    await expect(overdue).toHaveClass(/overdue/);
    await expect(page.getByRole('listitem').filter({ hasText: 'dez/2026' })).toContainText(
      'Cancelada',
    );
    await expect(page.getByRole('listitem').filter({ hasText: 'out/2026' })).toContainText('Paga');
  });

  test('CA-005.17: parcela com condomínio mostra a composição do valor', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page, { condo: 420, chargeCondo: true });
    await page.goto(`/contratos/${leaseId}/parcelas`);

    const first = page.getByRole('listitem').first();
    await expect(first).toContainText('R$ 1.920,00');
    await expect(first).toContainText('Aluguel R$ 1.500,00 + condomínio R$ 420,00');
  });
});
