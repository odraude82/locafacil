import { expect, test } from '@playwright/test';

import { leaseStartingToday, setPixKey, signedInOwner } from './support';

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

test.use({ permissions: ['clipboard-read', 'clipboard-write'] });

test.describe('Pix da parcela (spec 006)', () => {
  test('CA-006.11: abre o Pix da parcela e copia o código', async ({ page }) => {
    await signedInOwner(page);
    await setPixKey(page);
    const leaseId = await leaseStartingToday(page);
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await page.getByRole('listitem').first().getByRole('button', { name: 'Pix' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText('R$ 1.500,00');
    await expect(dialog.getByRole('img', { name: 'QR Code do Pix' })).toBeVisible();
    await expect(dialog).toContainText('Chave Pix: +5511987654321');
    const code = (await dialog.getByLabel('Pix copia e cola').inputValue()).trim();
    expect(code).toMatch(/^000201.*6304[0-9A-F]{4}$/);

    await dialog.getByRole('button', { name: 'Copiar código' }).click();
    await expect(page.getByText('Código copiado.')).toBeVisible();
    expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(code);
  });

  test('CA-006.12: parcela em atraso avisa que o Pix é sem multa e juros', async ({ page }) => {
    await signedInOwner(page);
    await setPixKey(page);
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
    await page.route('**/api/v1/charges/999001/pix', (route) =>
      route.fulfill({
        json: {
          payload:
            '00020126360014br.gov.bcb.pix0114+551198765432152040000530398654041500.005802BR6304ABCD',
          qrCodeSvg: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1 1"></svg>',
          amount: 1500,
          pixKey: '+5511987654321',
          pixKeyType: 'PHONE',
        },
      }),
    );
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await page.getByRole('button', { name: 'Pix' }).click();

    await expect(page.getByRole('dialog')).toContainText(
      'Este Pix tem o valor da parcela, sem multa e juros.',
    );
  });

  test('CA-006.13: sem chave Pix, leva a Meus dados', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await page.getByRole('listitem').first().getByRole('button', { name: 'Pix' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toContainText('Cadastre sua chave Pix para gerar o Pix');
    await dialog.getByRole('link', { name: 'Meus dados' }).click();
    await expect(page).toHaveURL(/\/perfil$/);
  });

  test('CA-006.14: parcela paga ou cancelada não tem o botão Pix', async ({ page }) => {
    await signedInOwner(page);
    await setPixKey(page);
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
          },
          {
            ...CHARGE,
            id: 2,
            referenceMonth: '2026-11-01',
            dueDate: '2026-12-05',
            status: 'CANCELED',
            overdue: false,
          },
          {
            ...CHARGE,
            id: 3,
            referenceMonth: '2026-12-01',
            dueDate: '2027-01-05',
            status: 'PENDING',
            overdue: false,
          },
        ],
      }),
    );
    await page.goto(`/contratos/${leaseId}/parcelas`);

    await expect(
      page
        .getByRole('listitem')
        .filter({ hasText: 'dez/2026' })
        .getByRole('button', { name: 'Pix' }),
    ).toBeVisible();
    await expect(
      page
        .getByRole('listitem')
        .filter({ hasText: 'out/2026' })
        .getByRole('button', { name: 'Pix' }),
    ).toHaveCount(0);
    await expect(
      page
        .getByRole('listitem')
        .filter({ hasText: 'nov/2026' })
        .getByRole('button', { name: 'Pix' }),
    ).toHaveCount(0);
  });
});
