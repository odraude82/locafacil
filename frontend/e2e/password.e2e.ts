import { APIRequestContext, expect, test } from '@playwright/test';

import { PASSWORD, signedInOwner } from './support';

const NEW_PASSWORD = 'senha-nova-456';

/** Link de redefinição que chegou ao Mailpit (docker-compose.yml) para o e-mail. */
async function resetLinkFor(request: APIRequestContext, email: string): Promise<string> {
  const mailpit = 'http://localhost:8025/api/v1';
  let link = '';
  await expect(async () => {
    const search = await request.get(`${mailpit}/search`, { params: { query: `to:${email}` } });
    const { messages } = (await search.json()) as { messages: { ID: string }[] };
    expect(messages).toHaveLength(1);
    const message = await request.get(`${mailpit}/message/${messages[0].ID}`);
    const { Text } = (await message.json()) as { Text: string };
    link = /http\S+\/redefinir-senha#token=\S+/.exec(Text)?.[0] ?? '';
    expect(link).not.toBe('');
  }).toPass({ timeout: 15_000 });
  return link;
}

test.describe('Senha', () => {
  test('CA-010.16: esqueci a senha, abro o link do e-mail, crio outra e entro com ela', async ({
    page,
  }) => {
    const { email } = await signedInOwner(page);
    await page.context().clearCookies();
    await page.goto('/entrar');
    await page.getByRole('link', { name: 'Esqueci minha senha' }).click();
    await page.getByLabel('E-mail').fill(email);
    await page.getByRole('button', { name: 'Enviar link' }).click();
    await expect(page.getByText('Se houver uma conta com este e-mail')).toBeVisible();

    await page.goto(await resetLinkFor(page.request, email));
    await expect(page.getByLabel('Nova senha')).toBeVisible();
    await expect(page).toHaveURL(/\/redefinir-senha$/);
    await page.getByLabel('Nova senha').fill(NEW_PASSWORD);
    await page.getByRole('button', { name: 'Salvar nova senha' }).click();

    await expect(page.getByText('Senha alterada. Entre com a nova senha.')).toBeVisible();
    await page.getByLabel('E-mail').fill(email);
    await page.getByLabel('Senha').fill(NEW_PASSWORD);
    await page.getByRole('button', { name: 'Entrar' }).click();
    await expect(page.getByRole('heading', { name: 'Olá, Ana!' })).toBeVisible();
  });

  test('CA-010.16: o link também funciona em um navegador com a conta aberta', async ({ page }) => {
    const { email } = await signedInOwner(page);
    await page.goto('/esqueci-senha');
    await page.getByLabel('E-mail').fill(email);
    await page.getByRole('button', { name: 'Enviar link' }).click();
    await page.goto(await resetLinkFor(page.request, email));
    await page.getByLabel('Nova senha').fill(NEW_PASSWORD);
    await page.getByRole('button', { name: 'Salvar nova senha' }).click();

    await expect(page).toHaveURL(/\/entrar$/);
    await expect(page.getByText('Senha alterada. Entre com a nova senha.')).toBeVisible();
  });

  test('CA-010.17: sem token ou com link inválido, mostra o erro e deixa pedir outro', async ({
    page,
  }) => {
    const invalid = page.getByText('Este link não é válido ou já venceu. Peça um novo.');
    await page.goto('/redefinir-senha');
    await expect(invalid).toBeVisible();

    // Mesma aba: só muda o que vem depois do "#", sem recarregar a página.
    await page.goto('/redefinir-senha#token=inexistente');
    await page.getByLabel('Nova senha').fill(NEW_PASSWORD);
    await page.getByRole('button', { name: 'Salvar nova senha' }).click();
    await expect(invalid).toBeVisible();

    await page.getByRole('link', { name: 'Pedir novo link' }).click();
    await expect(page).toHaveURL(/\/esqueci-senha$/);
    await expect(page.getByLabel('E-mail')).toBeVisible();
  });

  test('CA-010.18: troca a senha em Meus dados e continua logado', async ({ page }) => {
    await signedInOwner(page);
    await page.goto('/perfil');
    await page.getByLabel('Senha atual').fill('senha-errada-123');
    await page.getByLabel('Nova senha').fill(NEW_PASSWORD);
    await page.getByRole('button', { name: 'Trocar senha' }).click();
    await expect(page.getByText('A senha atual está incorreta.')).toBeVisible();

    await page.getByLabel('Senha atual').fill(PASSWORD);
    await page.getByRole('button', { name: 'Trocar senha' }).click();
    await expect(page.getByText('Senha alterada.')).toBeVisible();
    await expect(page.getByLabel('Senha atual')).toHaveValue('');
    await expect(page.getByLabel('Nova senha')).toHaveValue('');
    await expect(page.getByText('Informe sua senha atual.')).toBeHidden();

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Meus dados' })).toBeVisible();
  });
});
