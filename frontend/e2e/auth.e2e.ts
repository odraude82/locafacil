import { expect, test } from '@playwright/test';

import { INVITE_CODE, PASSWORD, pick, signedInOwner, uniqueEmail } from './support';

test.describe('Conta e login', () => {
  test('visitante cria conta e cai no início pedindo a chave Pix', async ({ page }) => {
    await page.goto('/entrar');
    await page.getByRole('link', { name: 'Tenho um convite' }).click();
    await page.getByRole('button', { name: 'Criar conta' }).click();
    await expect(page.getByText('Informe seu nome.')).toBeVisible();

    await page.getByLabel('Código de convite').fill(INVITE_CODE);
    await page.getByLabel('Seu nome').fill('Ana Souza');
    await page.getByLabel('E-mail').fill(uniqueEmail());
    await page.getByLabel('Senha').fill(PASSWORD);
    await page.getByRole('button', { name: 'Criar conta' }).click();

    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
    await expect(page.getByText('Primeiro passo: cadastre sua chave Pix')).toBeVisible();
  });

  test('sair, errar a senha e entrar de novo', async ({ page }) => {
    const { email } = await signedInOwner(page);
    await page.goto('/');
    await page.getByRole('button', { name: 'Sair' }).click();
    await expect(page).toHaveURL(/\/entrar$/);

    await page.getByLabel('E-mail').fill(email);
    await page.getByLabel('Senha').fill('senha-errada-123');
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.getByText('E-mail ou senha inválidos.')).toBeVisible();

    await page.getByLabel('Senha').fill(PASSWORD);
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
  });

  test('chave Pix inválida é recusada e celular é salvo normalizado', async ({ page }) => {
    await signedInOwner(page);
    await page.goto('/perfil');

    await pick(page, 'Tipo de chave', 'CPF');
    await page.getByLabel('Chave Pix').fill('111.111.111-11');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('Chave Pix inválida para o tipo escolhido.')).toBeVisible();

    await pick(page, 'Tipo de chave', 'Celular');
    await page.getByLabel('Chave Pix').fill('(11) 98765-4321');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('Dados salvos.')).toBeVisible();
    await expect(page.getByLabel('Chave Pix')).toHaveValue('+5511987654321');
  });
});
