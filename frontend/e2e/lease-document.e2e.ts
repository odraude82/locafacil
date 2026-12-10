import { Page, expect, test } from '@playwright/test';

import { createProperty, createTenant, leaseStartingToday, pick, signedInOwner } from './support';

const MAX_BYTES = 10 * 1024 * 1024;

function pdf(name: string, size = 2048) {
  const buffer = Buffer.alloc(size, 'x');
  buffer.write('%PDF-1.7\n');
  return { name, mimeType: 'application/pdf', buffer };
}

async function uploadViaApi(page: Page, leaseId: number, name: string): Promise<void> {
  const xsrf = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN');
  const response = await page.request.put(`/api/v1/leases/${leaseId}/document`, {
    multipart: { file: pdf(name) },
    headers: { 'X-XSRF-TOKEN': xsrf!.value },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
}

async function documentOf(page: Page, leaseId: number): Promise<{ filename: string } | null> {
  const response = await page.request.get(`/api/v1/leases/${leaseId}`);
  return ((await response.json()) as { document: { filename: string } | null }).document;
}

async function fillLease(page: Page): Promise<void> {
  await pick(page, 'Imóvel', 'Apto Centro');
  await pick(page, 'Inquilino', 'Carlos Pereira');
  await page.getByLabel('Valor do aluguel').fill('1.500,00');
  await page.getByLabel('Dia do vencimento').fill('10');
  await page.getByLabel('Data de início').fill('2027-01-15');
  await pick(page, 'Índice de reajuste', 'IPCA');
}

test.describe('PDF do contrato (spec 004b)', () => {
  test('CA-004b.10: cadastra o contrato com PDF e abre o arquivo pela lista', async ({ page }) => {
    await signedInOwner(page);
    await createProperty(page, 'Apto Centro');
    await createTenant(page, 'Carlos Pereira');
    await page.goto('/contratos/novo');

    await fillLease(page);
    await page.getByLabel('Arquivo do contrato (PDF)').setInputFiles(pdf('contrato-carlos.pdf'));
    await expect(page.getByText('contrato-carlos.pdf · 2 KB')).toBeVisible();
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page).toHaveURL(/\/contratos$/);
    const card = page.getByRole('listitem').filter({ hasText: 'Apto Centro' });
    // Abre em nova aba; o Chromium sem tela não mostra PDF, então o arquivo é conferido pela URL.
    const link = card.getByRole('link', { name: 'Ver PDF' });
    await expect(link).toHaveAttribute('target', '_blank');
    const href = await link.getAttribute('href');
    expect(href).toMatch(/^\/api\/v1\/leases\/\d+\/document$/);
    const response = await page.request.get(href!);
    expect(response.headers()['content-type']).toBe('application/pdf');
    expect((await response.body()).subarray(0, 5).toString()).toBe('%PDF-');
  });

  test('CA-004b.11: troca e remove o PDF na edição', async ({ page }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    await uploadViaApi(page, leaseId, 'v1.pdf');

    await page.goto(`/contratos/${leaseId}`);
    const section = page.getByRole('region', { name: 'Contrato assinado (PDF)' });
    await expect(section).toContainText('v1.pdf');
    await page.getByLabel('Arquivo do contrato (PDF)').setInputFiles(pdf('v2.pdf'));
    await expect(section).toContainText('v2.pdf');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page).toHaveURL(/\/contratos$/);
    expect(await documentOf(page, leaseId)).toMatchObject({ filename: 'v2.pdf' });

    await page.goto(`/contratos/${leaseId}`);
    await section.getByRole('button', { name: 'Remover' }).click();
    await expect(section).toContainText('O PDF será apagado.');
    await section.getByRole('button', { name: 'Confirmar' }).click();
    await expect(section.getByRole('button', { name: 'Escolher PDF' })).toBeVisible();
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page).toHaveURL(/\/contratos$/);
    await expect(page.getByRole('listitem').filter({ hasText: 'Apto Centro' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Ver PDF' })).toHaveCount(0);
    expect(await documentOf(page, leaseId)).toBeNull();
  });

  test('CA-004b.12: arquivo que não é PDF ou acima de 10 MB é recusado na hora', async ({
    page,
  }) => {
    await signedInOwner(page);
    const leaseId = await leaseStartingToday(page);
    const uploads: string[] = [];
    page.on('request', (r) => {
      if (r.method() === 'PUT' && r.url().endsWith('/document')) {
        uploads.push(r.url());
      }
    });
    await page.goto(`/contratos/${leaseId}`);
    const input = page.getByLabel('Arquivo do contrato (PDF)');
    const section = page.getByRole('region', { name: 'Contrato assinado (PDF)' });

    await input.setInputFiles({
      name: 'foto.pdf',
      mimeType: 'application/pdf',
      buffer: Buffer.from('não sou PDF'),
    });
    await expect(section.getByRole('alert')).toHaveText('O arquivo precisa ser um PDF.');

    await input.setInputFiles(pdf('grande.pdf', MAX_BYTES + 1));
    await expect(section.getByRole('alert')).toHaveText('O arquivo pode ter até 10 MB.');
    await expect(section.getByRole('button', { name: 'Escolher PDF' })).toBeVisible();
    expect(uploads).toEqual([]);
  });

  test('CA-004b.13: se o PDF falhar depois de criar o contrato, abre a edição com o aviso', async ({
    page,
  }) => {
    await signedInOwner(page);
    await createProperty(page, 'Apto Centro');
    await createTenant(page, 'Carlos Pereira');
    await page.route('**/api/v1/leases/*/document', (route) =>
      route.request().method() === 'PUT'
        ? route.fulfill({
            status: 413,
            json: { detail: 'O arquivo pode ter até 10 MB.', code: 'DOCUMENT_TOO_LARGE' },
          })
        : route.continue(),
    );
    await page.goto('/contratos/novo');

    await fillLease(page);
    await page.getByLabel('Arquivo do contrato (PDF)').setInputFiles(pdf('contrato.pdf'));
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page).toHaveURL(/\/contratos\/\d+$/);
    await expect(page.getByRole('heading', { name: 'Editar contrato' })).toBeVisible();
    await expect(page.getByRole('alert').first()).toHaveText(
      'O contrato foi salvo, mas o PDF não foi enviado: O arquivo pode ter até 10 MB.',
    );
  });
});
