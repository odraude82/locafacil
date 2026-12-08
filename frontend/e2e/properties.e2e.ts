import { expect, test } from '@playwright/test';

import { pick, signedInOwner } from './support';

test.describe('Imóveis', () => {
  test('cadastrar, editar, arquivar e reativar', async ({ page }) => {
    await signedInOwner(page);
    await page.goto('/imoveis');
    await expect(page.getByText('Cadastre seu primeiro imóvel')).toBeVisible();

    await page.getByRole('link', { name: 'Cadastrar imóvel' }).first().click();
    await page.getByLabel('Condomínio').fill('abc');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('Escolha o tipo do imóvel.')).toBeVisible();
    await expect(page.getByText('Valor inválido. Ex.: 420,00')).toBeVisible();

    await page.getByLabel('Apelido (opcional)').fill('Apto Centro');
    await pick(page, 'Tipo', 'Apartamento');
    await page.getByLabel('Rua').fill('Rua das Flores');
    await page.getByLabel('Número').fill('120');
    await page.getByLabel('Cidade').fill('Campinas');
    await pick(page, 'UF', 'SP');
    await page.getByLabel('CEP (opcional)').fill('13010-100');
    await page.getByLabel('Condomínio').fill('1.234,56');
    await page.getByLabel('IPTU por mês').fill('85.5');
    await page.getByRole('button', { name: 'Salvar' }).click();

    await expect(page.getByRole('heading', { name: 'Apto Centro' })).toBeVisible();
    await expect(page.getByText('Condomínio R$ 1.234,56')).toBeVisible();
    await expect(page.getByText('IPTU R$ 85,50/mês')).toBeVisible();

    await page.getByRole('link', { name: 'Editar' }).click();
    await expect(page.getByLabel('Condomínio')).toHaveValue('1234,56');
    await page.getByLabel('Número').fill('122');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('Rua das Flores, 122')).toBeVisible();

    await page.getByRole('button', { name: 'Arquivar' }).click();
    await expect(page.getByRole('heading', { name: 'Apto Centro' })).toBeHidden();
    await page.getByRole('radio', { name: 'Arquivados' }).click();
    await page.getByRole('button', { name: 'Reativar' }).click();
    await expect(page.getByText('Nenhum imóvel arquivado.')).toBeVisible();
  });

  test('imóvel inexistente ou de outro locador mostra "não encontrado"', async ({ page }) => {
    await signedInOwner(page);
    await page.goto('/imoveis/999999999');
    await expect(page.getByText('Imóvel não encontrado.')).toBeVisible();
  });
});
