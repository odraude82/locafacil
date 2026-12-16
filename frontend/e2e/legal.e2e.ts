import { Page, expect, test } from '@playwright/test';

import { signedInOwner } from './support';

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
});
