import { Page, expect, test } from '@playwright/test';

import { signedInOwner } from './support';

const PAGES = [
  ['Termos de uso', '/termos'],
  ['Política de privacidade', '/privacidade'],
] as const;

const FONT = 'Plus Jakarta Sans Variable';

test.describe('Spec 012 — termos e privacidade', () => {
  test('CA-012.8: nenhuma chamada a outro domínio, e a fonte da marca é usada', async ({
    page,
  }) => {
    const external: string[] = [];
    page.on('request', (r) => {
      const url = new URL(r.url());
      if (url.protocol.startsWith('http') && url.hostname !== 'localhost') {
        external.push(r.url());
      }
    });
    const expectBrandFont = async (p: Page, selector: string) => {
      await p.evaluate(() => document.fonts.ready);
      const family = await p
        .locator(selector)
        .first()
        .evaluate((e) => getComputedStyle(e).fontFamily);
      expect(family).toContain(FONT);
      const loaded = await p.evaluate(
        (name) => [...document.fonts].some((f) => f.family.includes(name) && f.status === 'loaded'),
        FONT,
      );
      expect(loaded).toBe(true);
    };

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expectBrandFont(page, 'h1');

    await page.goto('/criar-conta');
    await expect(page.getByRole('button', { name: 'Criar conta' })).toBeVisible();
    await expectBrandFont(page, 'h1');

    await signedInOwner(page);
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
    await expectBrandFont(page, 'h1');

    expect(external).toEqual([]);
  });

  test('CA-012.5: as páginas abrem pelo rodapé, com e sem sessão', async ({ page }) => {
    for (const signedIn of [false, true]) {
      if (signedIn) {
        await signedInOwner(page);
      }
      for (const [link, url] of PAGES) {
        await page.goto('/');
        await page.getByRole('contentinfo').getByRole('link', { name: link }).click();
        await expect(page).toHaveURL(new RegExp(`${url}$`));
        await expect(page.getByRole('heading', { level: 1, name: link })).toBeVisible();
      }
    }
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
  });

  test('CA-012.6: o cadastro mostra o aceite, e os links não perdem o que foi digitado', async ({
    page,
  }) => {
    await page.goto('/criar-conta');
    await expect(
      page.getByText(
        'Ao criar a conta, você concorda com os Termos de uso e declara que leu a Política de privacidade.',
      ),
    ).toBeVisible();
    await page.getByLabel('Seu nome').fill('Ana Souza');

    for (const [link, url] of PAGES) {
      const opened = page.waitForEvent('popup');
      await page.getByRole('link', { name: link }).click();
      const tab = await opened;
      await expect(tab).toHaveURL(new RegExp(`${url}$`));
      await expect(tab.getByRole('heading', { level: 1, name: link })).toBeVisible();
      await tab.close();
    }
    await expect(page.getByLabel('Seu nome')).toHaveValue('Ana Souza');
  });

  test('CA-012.7: a política traz responsável, contato, provedores, EUA e ANPD', async ({
    page,
  }) => {
    await page.goto('/privacidade');
    const text = page.getByRole('main');
    await expect(text.getByRole('heading', { name: 'Quem é o responsável' })).toBeVisible();
    await expect(text.getByText('contato@zealuguel.com.br').first()).toBeVisible();
    for (const provider of ['Fly.io', 'Neon', 'Resend']) {
      await expect(text.getByText(provider).first()).toBeVisible();
    }
    const transfer = text.getByRole('heading', { name: 'Seus dados ficam nos Estados Unidos' });
    await expect(transfer).toBeVisible();
    await expect(text).toContainText('não incluem as cláusulas-padrão brasileiras');
    await expect(text).not.toContainText('a definir');
    await expect(text.getByText(/reclamar à Autoridade Nacional de Proteção/)).toBeVisible();

    // O índice leva à seção.
    await text.getByRole('link', { name: 'Seus dados ficam nos Estados Unidos' }).click();
    await expect(transfer).toBeInViewport();
  });

  test('CA-012.4: as duas páginas mostram a mesma versão', async ({ page }) => {
    const versions: (string | null)[] = [];
    for (const [, url] of PAGES) {
      await page.goto(url);
      const version = page.getByText(/^Versão de \d{1,2} de [a-zç]+ de \d{4}$/);
      await expect(version).toBeVisible();
      versions.push(await version.textContent());
    }
    expect(versions[0]).toBe(versions[1]);
  });

  test('CA-012.9: em 360 px, as páginas não têm rolagem lateral', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 740 });
    for (const [title, url] of PAGES) {
      await page.goto(url);
      await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
      const overflow = await page.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
      );
      expect(overflow).toBe(0);
    }
  });
});
