import { expect, test } from '@playwright/test';

import { signedInOwner } from './support';

const HEADLINE = 'Seus aluguéis cobrados e conferidos, sem planilha.';

test.describe('Spec 009 — página inicial', () => {
  test('CA-009.2: visitante vê a página inicial e chega ao cadastro', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1, name: HEADLINE })).toBeVisible();

    await page.getByRole('link', { name: 'Criar conta grátis' }).first().click();
    await expect(page).toHaveURL(/\/criar-conta$/);
    await expect(page.getByRole('button', { name: 'Criar conta' })).toBeVisible();
  });

  test('CA-009.3: visitante clica em "Entrar" e chega ao login', async ({ page }) => {
    await page.goto('/');
    await page.getByRole('link', { name: 'Entrar', exact: true }).click();
    await expect(page).toHaveURL(/\/entrar$/);
    await expect(page.getByRole('button', { name: 'Entrar' })).toBeVisible();
  });

  test('CA-009.4: locador logado vê o painel em /; ao sair, volta à página inicial', async ({
    page,
  }) => {
    await signedInOwner(page);
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
    await expect(page.getByRole('heading', { level: 1, name: HEADLINE })).toHaveCount(0);

    await page.getByRole('button', { name: 'Sair' }).click();
    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByRole('heading', { level: 1, name: HEADLINE })).toBeVisible();
  });

  test('CA-009.5: mostra os recursos do v1 como "Em breve"', async ({ page }) => {
    await page.goto('/');
    for (const feature of [
      'Lembretes e WhatsApp',
      'Reajuste automático',
      'Relatório do Carnê-Leão',
    ]) {
      const card = page.getByRole('listitem').filter({ hasText: feature });
      await expect(card.getByText('Em breve')).toBeVisible();
    }
  });

  test('CA-011.12: grátis para 1 imóvel, "Em breve" para mais, sem o preço antigo', async ({
    page,
  }) => {
    await page.goto('/');
    const prices = page.getByRole('region', { name: 'Preço simples' });
    await expect(prices.getByText('1 imóvel', { exact: true })).toBeVisible();
    await expect(prices.getByText('Grátis', { exact: true })).toBeVisible();
    await expect(prices.getByText('Mais imóveis', { exact: true })).toBeVisible();
    await expect(prices.getByText('Em breve', { exact: true })).toBeVisible();

    const html = await page.content(); // Inclui a descrição do index.html.
    expect(html).toContain('Grátis para 1 imóvel.');
    expect(html).not.toContain('2 imóveis');
    expect(html).not.toContain('29,90');
  });

  test('CA-009.6: no celular, sem rolagem lateral e com o convite visível', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 740 });
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1, name: HEADLINE })).toBeVisible();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );
    expect(overflow).toBe(0);
    await expect(
      page
        .getByRole('region', { name: HEADLINE })
        .getByRole('link', { name: 'Criar conta grátis' }),
    ).toBeInViewport();
  });
});
