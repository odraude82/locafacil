import { Page, expect, test } from '@playwright/test';

import { apiPost, createProperty, pick, signedInOwner } from './support';

const NOTICE =
  'Por enquanto, cada conta pode ter 1 imóvel ativo. Para cadastrar outro, arquive o atual.';

const createLink = (page: Page) => page.getByRole('link', { name: 'Cadastrar imóvel' });

/** Precisa do backend com PROPERTY_LIMIT no padrão (1). */
test.describe('Spec 011 — limite de 1 imóvel', () => {
  test('CA-011.9: no limite, o aviso substitui o botão; ao arquivar, o botão volta', async ({
    page,
  }) => {
    await signedInOwner(page);
    await page.goto('/imoveis/novo');
    await page.getByLabel('Apelido (opcional)').fill('Apto Centro');
    await pick(page, 'Tipo', 'Apartamento');
    await page.getByLabel('Rua').fill('Rua das Flores');
    await page.getByLabel('Número').fill('120');
    await page.getByLabel('Cidade').fill('Campinas');
    await pick(page, 'UF', 'SP');
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page.getByRole('heading', { name: 'Apto Centro' })).toBeVisible();
    await expect(page.getByText(NOTICE)).toBeVisible();
    await expect(createLink(page)).toHaveCount(0);

    await page.getByRole('radio', { name: 'Arquivados' }).click();
    await expect(page.getByText('Nenhum imóvel arquivado.')).toBeVisible();
    await expect(page.getByText(NOTICE)).toBeVisible();

    await page.getByRole('radio', { name: 'Ativos' }).click();
    await page.getByRole('button', { name: 'Arquivar' }).click();
    await expect(createLink(page).first()).toBeVisible();
    await expect(page.getByText(NOTICE)).toHaveCount(0);
  });

  test('CA-011.10: no limite, o endereço do cadastro mostra o aviso sem o formulário', async ({
    page,
  }) => {
    await signedInOwner(page);
    const { id } = await createProperty(page);
    await page.goto('/imoveis/novo');
    await expect(page.getByText(NOTICE)).toBeVisible();
    await expect(page.getByLabel('Rua')).toHaveCount(0);

    await page.getByRole('link', { name: 'Voltar para imóveis' }).click();
    await expect(page).toHaveURL(/\/imoveis$/);

    await page.goto(`/imoveis/${id}`);
    await expect(page.getByLabel('Rua')).toHaveValue('Rua das Flores');
  });

  test('CA-011.11: no limite, reativar mostra o erro e o imóvel continua arquivado', async ({
    page,
  }) => {
    await signedInOwner(page);
    const { id } = await createProperty(page, 'Casa Antiga');
    await apiPost(page, `/api/v1/properties/${id}/archive`, null);
    await createProperty(page, 'Apto Centro');

    await page.goto('/imoveis');
    await page.getByRole('radio', { name: 'Arquivados' }).click();
    await page.getByRole('button', { name: 'Reativar' }).click();
    await expect(page.getByRole('alert')).toHaveText(
      'Por enquanto, cada conta pode ter 1 imóvel ativo. Para usar outro, arquive o atual.',
    );
    await expect(page.getByRole('heading', { name: 'Casa Antiga' })).toBeVisible();
  });
});
