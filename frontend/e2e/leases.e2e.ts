import { expect, test } from '@playwright/test';

import { apiPost, createProperty, createTenant, pick, signedInOwner } from './support';

test.describe('Contratos (spec 004)', () => {
  test('CA-004.13: cadastra contrato e vê na lista', async ({ page }) => {
    await signedInOwner(page);
    await createProperty(page, 'Apto Centro');
    await createTenant(page, 'Carlos Pereira');

    await page.goto('/');
    await page.getByRole('link', { name: 'Contratos' }).click();
    await page.getByRole('link', { name: 'Cadastrar contrato' }).first().click();

    await pick(page, 'Imóvel', 'Apto Centro');
    await pick(page, 'Inquilino', 'Carlos Pereira');
    await page.getByLabel('Valor do aluguel').fill('1.500,00');
    await page.getByLabel('Dia do vencimento').fill('10');
    await page.getByLabel('Data de início').fill('2027-01-15');
    await pick(page, 'Índice de reajuste', 'IPCA');
    await page.getByLabel('Multa (%)').fill('10');
    await page.getByLabel('Juros ao mês (%)').fill('1');
    await page.getByRole('checkbox', { name: 'Cobrar o condomínio junto' }).check();
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page).toHaveURL(/\/contratos$/);
    const card = page.getByRole('listitem').filter({ hasText: 'Apto Centro' });
    await expect(card).toContainText('Carlos Pereira');
    await expect(card).toContainText('R$ 1.500,00');
    await expect(card).toContainText('vence todo dia 10');
    await expect(card).toContainText('15/01/2027 a 14/07/2029');
    await expect(card).toContainText('IPCA');
  });

  test('CA-004.14: mostra o término antes de salvar, com prazo sugerido de 30 meses', async ({
    page,
  }) => {
    await signedInOwner(page);
    await createProperty(page);
    await createTenant(page);
    await page.goto('/contratos/novo');

    await expect(page.getByLabel('Prazo (meses)')).toHaveValue('30');
    await page.getByLabel('Data de início').fill('2027-01-15');
    await expect(page.getByText('Termina em 14/07/2029')).toBeVisible();
    await page.getByLabel('Prazo (meses)').fill('12');
    await expect(page.getByText('Termina em 14/01/2028')).toBeVisible();
  });

  test('CA-004.15: formulário vazio mostra os erros e não envia nada', async ({ page }) => {
    await signedInOwner(page);
    await createProperty(page);
    await createTenant(page);
    const posts: string[] = [];
    page.on('request', (r) => {
      if (r.method() === 'POST' && r.url().includes('/api/v1/leases')) {
        posts.push(r.url());
      }
    });
    await page.goto('/contratos/novo');

    await page.getByRole('button', { name: 'Salvar' }).click();
    for (const message of [
      'Escolha o imóvel.',
      'Escolha o inquilino.',
      'Informe o valor do aluguel.',
      'Informe o dia do vencimento.',
      'Informe a data de início.',
      'Escolha o índice de reajuste.',
    ]) {
      await expect(page.getByText(message)).toBeVisible();
    }
    expect(posts).toEqual([]);
  });

  test('CA-004.16: sem imóvel ou inquilino ativo, avisa e leva ao cadastro', async ({ page }) => {
    await signedInOwner(page);
    await page.goto('/contratos/novo');
    await expect(page.getByText('Para cadastrar um contrato, você precisa de')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Cadastrar imóvel' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Cadastrar inquilino' })).toBeVisible();

    await createProperty(page);
    await page.reload();
    await expect(page.getByRole('link', { name: 'Cadastrar imóvel' })).toBeHidden();
    await page.getByRole('link', { name: 'Cadastrar inquilino' }).click();
    await expect(page).toHaveURL(/\/inquilinos\/novo$/);
  });

  test('CA-004.17: encerra contrato pela lista', async ({ page }) => {
    await signedInOwner(page);
    const property = await createProperty(page, 'Casa da Praia');
    const tenant = await createTenant(page, 'Bia Lima');
    await apiPost(page, '/api/v1/leases', {
      propertyId: property.id,
      tenantId: tenant.id,
      rentAmount: 2000,
      dueDay: 5,
      startDate: '2027-01-01',
      durationMonths: 12,
      adjustmentIndex: 'IGPM',
    });
    await page.goto('/contratos');

    await page.getByRole('button', { name: 'Encerrar' }).click();
    await page.getByLabel('Data de encerramento').fill('2027-06-30');
    await page.getByRole('button', { name: 'Confirmar encerramento' }).click();

    await expect(page.getByRole('heading', { name: 'Casa da Praia' })).toBeHidden();
    await page.getByRole('radio', { name: 'Encerrados' }).click();
    const card = page.getByRole('listitem').filter({ hasText: 'Casa da Praia' });
    await expect(card).toContainText('Encerrado em 30/06/2027');
    await expect(card.getByRole('link', { name: 'Editar' })).toHaveCount(0);
  });

  test('no celular a lista de contratos cabe na tela', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 760 });
    await signedInOwner(page);
    await page.goto('/contratos');
    await expect(page.getByText('Cadastre seu primeiro contrato')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      360,
    );
  });
});
