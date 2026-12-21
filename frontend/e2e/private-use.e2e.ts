import { expect, test } from '@playwright/test';

import { INVITE_CODE, PASSWORD, signedInOwner, uniqueEmail } from './support';

test.describe('Spec 013 — uso privado', () => {
  test('CA-013.7: visitante em / vai para o login; locador vê o painel e, ao sair, volta ao login', async ({
    page,
  }) => {
    await page.goto('/');
    await expect(page).toHaveURL(/\/entrar$/);
    await expect(page.getByRole('button', { name: 'Entrar' })).toBeVisible();

    await signedInOwner(page);
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
    await page.getByRole('button', { name: 'Sair' }).click();
    await expect(page).toHaveURL(/\/entrar$/);
  });

  test('CA-013.8: o link do convite preenche o código, e a conta é criada', async ({ page }) => {
    await page.goto(`/criar-conta#convite=${INVITE_CODE}`);
    await expect(page.getByLabel('Código de convite')).toHaveValue(INVITE_CODE);
    await page.getByLabel('Seu nome').fill('Ana Souza');
    await page.getByLabel('E-mail').fill(uniqueEmail());
    await page.getByLabel('Senha').fill(PASSWORD);
    await page.getByRole('button', { name: 'Criar conta' }).click();
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
  });

  test('CA-013.2: código errado mostra a mensagem e não cria a conta', async ({ page }) => {
    await page.goto('/criar-conta#convite=errado');
    await page.getByLabel('Seu nome').fill('Ana Souza');
    await page.getByLabel('E-mail').fill(uniqueEmail());
    await page.getByLabel('Senha').fill(PASSWORD);
    await page.getByRole('button', { name: 'Criar conta' }).click();
    await expect(page.getByRole('alert')).toHaveText(
      'Convite inválido. Peça um novo a quem convidou você.',
    );
  });

  test('CA-013.9: páginas públicas com noindex, sem preço nem "Em breve"', async ({ page }) => {
    for (const url of ['/', '/criar-conta', '/esqueci-senha', '/termos', '/privacidade']) {
      await page.goto(url);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', /noindex/);
      await expect(page.locator('body')).not.toContainText(/Em breve|R\$|Preço/);
    }
  });
});
