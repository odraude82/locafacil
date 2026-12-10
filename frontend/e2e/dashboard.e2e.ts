import { Page, expect, test } from '@playwright/test';

import { leaseStartingToday, signedInOwner } from './support';

/** Parcela do painel com os campos da lista do contrato (spec 008). */
function charge(overrides: Record<string, unknown>) {
  return {
    id: 999001,
    leaseId: 1,
    propertyLabel: 'Casa Jardim',
    tenantName: 'Bruno',
    referenceMonth: '2027-02-01',
    periodStart: '2027-02-01',
    periodEnd: '2027-02-28',
    dueDate: '2027-03-05',
    rentAmount: 1200,
    condoAmount: 0,
    iptuAmount: 0,
    amount: 1200,
    status: 'PENDING',
    overdue: true,
    daysLate: 10,
    ...overrides,
  };
}

/** Exemplo da spec, com hoje = 15/03/2027. */
function example(leaseId: number) {
  return {
    today: '2027-03-15',
    received: { month: '2027-03-01', total: 3170, count: 2 },
    overdue: { total: 1200, count: 1, charges: [charge({ leaseId })] },
    upcoming: {
      from: '2027-03-15',
      to: '2027-04-13',
      charges: [
        charge({
          id: 999002,
          leaseId,
          propertyLabel: 'Sala 302',
          tenantName: 'Carla',
          dueDate: '2027-03-20',
          amount: 800,
          rentAmount: 800,
          overdue: false,
          daysLate: null,
        }),
      ],
    },
  };
}

const EMPTY = {
  today: '2027-03-15',
  received: { month: '2027-03-01', total: 0, count: 0 },
  overdue: { total: 0, count: 0, charges: [] },
  upcoming: { from: '2027-03-15', to: '2027-04-13', charges: [] },
};

async function mockDashboard(page: Page, body: () => unknown): Promise<void> {
  await page.route('**/api/v1/dashboard', (route) => route.fulfill({ json: body() }));
}

test.describe('Painel (spec 008)', () => {
  test('CA-008.8: mostra os resumos e a parcela em atraso em destaque', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await mockDashboard(page, () => example(leaseId));
    await page.goto('/');

    const panel = page.getByRole('region', { name: 'Painel' });
    await expect(panel).toContainText('Recebido em março');
    await expect(panel).toContainText('R$ 3.170,00');
    await expect(panel).toContainText('2 pagamentos');
    await expect(panel).toContainText('Próximos 30 dias');
    await expect(panel).toContainText('R$ 800,00');

    const overdue = panel.getByRole('list', { name: 'Parcelas em atraso' }).getByRole('listitem');
    await expect(overdue).toHaveCount(1);
    await expect(overdue).toContainText('Casa Jardim · Bruno');
    await expect(overdue).toContainText('fev/2027 · vence em 05/03/2027');
    await expect(overdue).toContainText('R$ 1.200,00');
    await expect(overdue).toContainText('10 dias de atraso');
    await expect(overdue).toHaveClass(/overdue/);
  });

  test('CA-008.9: "Recebi" no painel registra o pagamento e atualiza o painel', async ({
    page,
  }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    let paid = false;
    await mockDashboard(page, () => {
      const body = example(leaseId);
      if (paid) {
        body.received = { ...body.received, total: 4370, count: 3 };
        body.overdue = { total: 0, count: 0, charges: [] };
      }
      return body;
    });
    await page.route('**/api/v1/charges/999001/amount-due*', (route) =>
      route.fulfill({
        json: {
          date: '2027-03-15',
          daysLate: 0,
          amount: 1200,
          lateFee: 0,
          interest: 0,
          total: 1200,
        },
      }),
    );
    await page.route('**/api/v1/charges/999001/payment', (route) => {
      paid = true;
      return route.fulfill({
        json: {
          ...charge({}),
          status: 'PAID',
          overdue: false,
          paidAt: '2027-03-15',
          paidAmount: 1200,
        },
      });
    });
    await page.goto('/');

    const panel = page.getByRole('region', { name: 'Painel' });
    await panel
      .getByRole('list', { name: 'Parcelas em atraso' })
      .getByRole('button', { name: 'Recebi' })
      .click();
    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText('Registrar pagamento');
    await dialog.getByRole('button', { name: 'Confirmar pagamento' }).click();

    await expect(dialog).toBeHidden();
    await expect(panel).toContainText('Pagamento registrado.');
    await expect(panel).toContainText('Nenhuma parcela em atraso.');
    await expect(panel).toContainText('R$ 4.370,00');
    await expect(panel).toContainText('3 pagamentos');
  });

  test('CA-008.10: listas vazias mostram as mensagens; sem contrato, o painel não aparece', async ({
    page,
  }) => {
    await signedInOwner(page);
    await page.goto('/');
    await expect(page.getByRole('heading', { name: /Primeiro passo/ })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Painel' })).toHaveCount(0);

    await leaseStartingToday(page);
    await mockDashboard(page, () => EMPTY);
    await page.reload();

    const panel = page.getByRole('region', { name: 'Painel' });
    await expect(panel).toContainText('Nenhuma parcela em atraso.');
    await expect(panel).toContainText('Nenhuma parcela vence nos próximos 30 dias.');
    await expect(panel).toContainText('0 pagamentos');
  });

  test('CA-008.11: o título da parcela leva às parcelas do contrato', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await mockDashboard(page, () => example(leaseId));
    await page.goto('/');

    await page
      .getByRole('list', { name: 'Próximos vencimentos' })
      .getByRole('link', { name: 'Sala 302 · Carla' })
      .click();

    await expect(page).toHaveURL(new RegExp(`/contratos/${leaseId}/parcelas$`));
    await expect(page.getByRole('heading', { name: 'Parcelas' })).toBeVisible();
  });
});
