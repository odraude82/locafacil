import { Page, expect, test } from '@playwright/test';

import { apiPost, leaseStartingToday, signedInOwner } from './support';

const CHARGE = {
  periodStart: '2026-11-01',
  periodEnd: '2026-11-30',
  rentAmount: 1500,
  condoAmount: 0,
  iptuAmount: 0,
  amount: 1500,
  paidAt: null,
  paidAmount: null,
};

/** Hoje no fuso do backend (America/Sao_Paulo), em ISO: é a data que a janela sugere. */
function todayIso(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Sao_Paulo' }).format(new Date());
}

function todayBr(): string {
  const [y, m, d] = todayIso().split('-');
  return `${d}/${m}/${y}`;
}

async function firstChargeId(page: Page, leaseId: number): Promise<number> {
  const response = await page.request.get(`/api/v1/leases/${leaseId}/charges`);
  const charges = (await response.json()) as { id: number }[];
  return charges[0].id;
}

test.describe('Baixa manual (spec 007)', () => {
  test('CA-007.15: registra o pagamento com a data de hoje e o valor da parcela', async ({
    page,
  }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await page.getByRole('listitem').first().getByRole('button', { name: 'Recebi' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText('Registrar pagamento');
    await expect(dialog.getByLabel('Data do pagamento')).toHaveValue(todayIso());
    await expect(dialog.getByLabel('Valor recebido')).toHaveValue('1500,00');
    await dialog.getByRole('button', { name: 'Confirmar pagamento' }).click();

    await expect(dialog).toBeHidden();
    await expect(page.getByText('Pagamento registrado.')).toBeVisible();
    const first = page.getByRole('listitem').first();
    await expect(first).toContainText(`Paga em ${todayBr()} — R$ 1.500,00`);
    await expect(first.getByRole('button', { name: 'Recebi' })).toHaveCount(0);
  });

  test('CA-007.16: parcela em atraso sugere o valor com multa e juros', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await page.route(`**/api/v1/leases/${leaseId}/charges`, (route) =>
      route.fulfill({
        json: [
          {
            ...CHARGE,
            id: 999001,
            referenceMonth: '2026-10-01',
            dueDate: '2026-11-05',
            status: 'PENDING',
            overdue: true,
          },
        ],
      }),
    );
    await page.route('**/api/v1/charges/999001/amount-due*', (route) =>
      route.fulfill({
        json: {
          date: todayIso(),
          daysLate: 15,
          amount: 1500,
          lateFee: 150,
          interest: 7.5,
          total: 1657.5,
        },
      }),
    );
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await page.getByRole('button', { name: 'Recebi' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText(
      'Pago com 15 dias de atraso: multa R$ 150,00 + juros R$ 7,50 (percentuais do contrato).',
    );
    await expect(dialog.getByLabel('Valor recebido')).toHaveValue('1657,50');
    const useChargeAmount = dialog.getByRole('button', { name: /Usar valor da parcela/ });
    await expect(useChargeAmount).toContainText('Usar valor da parcela (R$ 1.500,00)');
    await useChargeAmount.click();
    await expect(dialog.getByLabel('Valor recebido')).toHaveValue('1500,00');
  });

  test('CA-007.17: desfazer o pagamento volta a parcela para em aberto', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    const chargeId = await firstChargeId(page, leaseId);
    await apiPost(page, `/api/v1/charges/${chargeId}/payment`, {
      paidAt: todayIso(),
      paidAmount: 1500,
    });
    await page.goto(`/contratos/${leaseId}/parcelas`);
    const first = page.getByRole('listitem').first();
    await expect(first).toContainText('Paga em');

    await first.getByRole('button', { name: 'Desfazer pagamento' }).click();
    await expect(first).toContainText('A parcela volta a ficar em aberto.');
    await first.getByRole('button', { name: 'Confirmar' }).click();

    await expect(first).toContainText('A vencer');
    await expect(first).not.toContainText('Paga em');
    await expect(first.getByRole('button', { name: 'Recebi' })).toBeVisible();
  });

  test('CA-007.18: paga com valor menor mostra a diferença; paga e cancelada sem ações de cobrança', async ({
    page,
  }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await page.route(`**/api/v1/leases/${leaseId}/charges`, (route) =>
      route.fulfill({
        json: [
          {
            ...CHARGE,
            id: 1,
            referenceMonth: '2026-10-01',
            dueDate: '2026-11-05',
            status: 'PAID',
            overdue: false,
            paidAt: '2026-11-04',
            paidAmount: 1400,
          },
          {
            ...CHARGE,
            id: 2,
            referenceMonth: '2026-11-01',
            dueDate: '2026-12-05',
            status: 'CANCELED',
            overdue: false,
          },
        ],
      }),
    );
    await page.goto(`/contratos/${leaseId}/parcelas`);

    const paid = page.getByRole('listitem').filter({ hasText: 'out/2026' });
    await expect(paid).toContainText('Paga em 04/11/2026 — R$ 1.400,00');
    await expect(paid).toContainText('R$ 100,00 a menos que o valor da parcela.');
    const canceled = page.getByRole('listitem').filter({ hasText: 'nov/2026' });
    for (const item of [paid, canceled]) {
      await expect(item.getByRole('button', { name: 'Recebi' })).toHaveCount(0);
      await expect(item.getByRole('button', { name: 'Pix' })).toHaveCount(0);
    }
    await expect(canceled.getByRole('button', { name: 'Desfazer pagamento' })).toHaveCount(0);
  });
});
