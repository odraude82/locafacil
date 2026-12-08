import { expect, test } from '@playwright/test';

import { signedInOwner } from './support';

test.describe('Inquilinos', () => {
  test('CPF nunca aparece inteiro e é mantido ao editar', async ({ page }) => {
    const apiBodies: string[] = [];
    page.on('response', async (r) => {
      if (r.url().includes('/api/v1/tenants')) {
        apiBodies.push(await r.text().catch(() => ''));
      }
    });
    await signedInOwner(page);
    await page.goto('/inquilinos/novo');

    await page.getByLabel('CPF (opcional)').fill('111.111.111-11');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('Informe o nome.')).toBeVisible();
    await expect(page.getByText('CPF inválido.')).toBeVisible();

    await page.getByLabel('Nome completo').fill('Carlos Pereira');
    await page.getByLabel('CPF (opcional)').fill('529.982.247-25');
    await page.getByLabel('Celular').fill('(11) 98765-4321');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByText('CPF ***.982.247-**')).toBeVisible();
    await expect(page.getByText('(11) 98765-4321')).toBeVisible();

    await page.getByRole('link', { name: 'Editar' }).click();
    await expect(
      page.getByText('Atual: ***.982.247-**. Deixe em branco para manter.'),
    ).toBeVisible();
    await expect(page.getByLabel('Novo CPF (opcional)')).toHaveValue('');
    await page.getByLabel('Nome completo').fill('Carlos P. Pereira');
    await page.getByRole('button', { name: 'Salvar' }).click();
    await expect(page.getByRole('heading', { name: 'Carlos P. Pereira' })).toBeVisible();
    await expect(page.getByText('CPF ***.982.247-**')).toBeVisible();

    expect(apiBodies.length).toBeGreaterThan(0);
    for (const body of apiBodies) {
      expect(body).not.toContain('52998224725');
    }
  });

  test('no celular a lista cabe na tela', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 760 });
    await signedInOwner(page);
    await page.goto('/inquilinos');
    await expect(page.getByText('Cadastre seu primeiro inquilino')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      360,
    );
  });
});
