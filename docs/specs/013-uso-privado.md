# Spec 013 — Uso privado, só com convite

- **Status:** Implementada
- **Item do escopo:** fora da lista numerada; substitui o lançamento público (mudança de rumo de 2026-12-21)
- **Depende de:** conta e cadastro (já implementados), 009 (página inicial), 011 (limite), 012 (textos legais)
- **Altera:** 009 (quem vê a página inicial), 011 (valor do limite e textos de preço), 012 (textos)

## Objetivo

O zéAluguel deixa de ser um produto aberto ao público. É usado só pelo dono e por alguns amigos
convidados, de graça, sem plano pago nem divulgação. Quem não foi convidado não cria conta.

## Fora do escopo

- **Convite individual, com validade e uso único**: para poucos amigos, um código compartilhado basta.
- **Remover os recursos de aluguel** (parcelas, Pix, baixa manual): continuam; são o motivo de usar o
  sistema. "Sem cobrança" se refere a cobrar pelo uso do zéAluguel.
- **Apagar a página inicial, o domínio ou qualquer dado**.

## Regras de negócio

- **R-013.1 — Convite.** Criar conta exige o código de convite, definido em `SIGNUP_CODE`. O servidor
  confere; esconder o botão na tela não basta.
- **R-013.2 — Fechado por padrão.** Sem `SIGNUP_CODE`, ninguém cria conta, e o sistema sobe normalmente.
- **R-013.3 — Tentativas.** Código errado conta para um limite por IP, como as falhas de login. A
  comparação é em tempo constante, e o código nunca aparece em logs.
- **R-013.4 — Ordem.** O código é conferido antes do e-mail: sem convite, não dá para descobrir quem
  tem conta.
- **R-013.5 — Contas existentes.** Login, troca e recuperação de senha não mudam. Trocar ou apagar o
  código não afeta quem já tem conta.
- **R-013.6 — Página inicial.** Visitante sem sessão que abre `/` vai para `/entrar` (decisão 1).
- **R-013.7 — Buscadores.** Todas as páginas pedem para não ser indexadas (`noindex`).
- **R-013.8 — Preço.** Nenhuma tela fala em preço, plano ou "Em breve".

## Dados

Nenhuma tabela nova.

| Variável | Uso | Padrão |
|---|---|---|
| `SIGNUP_CODE` | código de convite (segredo) | vazio: cadastro fechado |
| `PROPERTY_LIMIT` | já existe (spec 011) | `1`; 10 nos apps do Fly.io (decisão 2) |

## API

| Método | Rota | O que muda |
|---|---|---|
| `POST` | `/api/v1/auth/signup` | ganha `inviteCode`; pode responder 403 `INVALID_INVITE` |

| Código | HTTP | Mensagem |
|---|---|---|
| `INVALID_INVITE` | 403 | Convite inválido. Peça um novo a quem convidou você. |

A mensagem é a mesma com código errado, ausente ou cadastro fechado.

## Telas

- **Criar conta:** campo "Código de convite", já preenchido quando o link traz `#convite=...`. O código
  vai depois do `#` para não chegar aos logs do servidor.
- **Entrar:** o link para criar conta vira "Tenho um convite".
- **Termos e privacidade:** dizem que o uso é restrito a convidados e gratuito; nova data de versão.

## Critérios de aceite

- **CA-013.1** — Dado `SIGNUP_CODE` definido, quando o cadastro traz o código certo, então responde 201.
- **CA-013.2** — Com código errado ou ausente, responde 403 `INVALID_INVITE` e nada é gravado.
- **CA-013.3** — Sem `SIGNUP_CODE`, qualquer cadastro responde 403, inclusive com código vazio.
- **CA-013.4** — Com código errado e e-mail já cadastrado, a resposta é igual à de e-mail novo.
- **CA-013.5** — Depois de várias tentativas erradas do mesmo IP, o cadastro responde 429.
- **CA-013.6** — Com o cadastro fechado, quem já tem conta entra e recupera a senha normalmente.
- **CA-013.7** — Visitante que abre `/` chega a `/entrar`; locador com sessão continua vendo o painel.
- **CA-013.8** — O link com `#convite=...` abre "Criar conta" com o código preenchido.
- **CA-013.9** — As páginas têm `noindex`, e nenhuma tela aberta a visitantes mostra preço ou "Em breve".

## Decisões

Respondidas em 2026-12-21 (todas as recomendações aprovadas):

1. Visitante em `/` vai direto para `/entrar`. O código da página de apresentação fica em
   `features/landing`, sem rota → R-013.6.
2. Limite de 10 imóveis por conta, por `PROPERTY_LIMIT` em `fly.toml` e `fly.hml.toml`; o padrão do
   código continua 1 → Dados.
3. Os amigos usam o app de produção (`zealuguel`); a homologação fica para testes, também com convite.

## Tarefas

- [x] **T-013.1** — Convite no backend: `SIGNUP_CODE`, 403 e limite por IP. Critérios: CA-013.1,
  CA-013.2, CA-013.3, CA-013.4, CA-013.5, CA-013.6.
- [x] **T-013.2** — Telas: campo e link do convite, `/` para o login, rodapé legal no login. Critérios:
  CA-013.7, CA-013.8.
- [x] **T-013.3** — `noindex`, textos sem preço, termos e privacidade, limite de 10 nos `fly*.toml`,
  critérios removidos nas specs 009 e 011 e validador ignorando critério riscado. Critérios: CA-013.9.

## Para publicar

Passos manuais, só depois de a empresa confirmar que este uso é aceito:

1. Definir o código em cada app: `fly secrets set -a zealuguel SIGNUP_CODE=...` (e em `zealuguel-hml`,
   com outro código). Usar só letras e números, com 16 ou mais caracteres.
2. Publicar os dois apps com `fly deploy` e `fly deploy -c fly.hml.toml`, ambos com `--ha=false`.
3. Enviar aos amigos `https://zealuguel.com.br/criar-conta#convite=<código>`.

## Histórico

- 2026-12-21 — rascunho.
- 2026-12-21 — decisões respondidas; spec aprovada e dividida em 3 tarefas.
- 2026-12-21 — implementada; `scripts/validate-spec.sh 013` passa (9 critérios). Os passos de "Para publicar" estão pendentes.
