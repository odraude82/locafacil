# Spec 010 — E-mail, recuperação e troca de senha

- **Status:** Implementada
- **Item do escopo:** complementa o v0, item 1 (autenticação) do `AGENTS.md`; necessária para o lançamento
- **Depende de:** conta, login e perfil (já implementados)
- **É base para:** v1, item 9 — lembretes por e-mail (reaproveita o envio)

## Objetivo

O locador que esqueceu a senha volta a entrar sozinho, por um link enviado ao seu e-mail, e quem
está logado consegue trocar a senha. Hoje nenhum dos dois é possível. A spec também cria o envio de
e-mail do sistema e limita o abuso das rotas públicas por IP.

## Fora do escopo

- **Confirmação do e-mail no cadastro**: ver decisão 2.
- **Troca do e-mail da conta**: exige confirmar o endereço novo; fica para quando houver pedido.
- **Lembretes ao inquilino** e qualquer outro e-mail além dos dois desta spec: v1.
- **Reenvio automático e fila de e-mails**: se o envio falhar, o locador pede outro link. A fila
  entra com os lembretes, se for necessária.
- **Verificação em duas etapas, login social e CAPTCHA**.

## Regras de negócio

### Esqueci minha senha

- **R-010.1 — Pedido.** O visitante informa o e-mail. A resposta é sempre a mesma, exista ou não a
  conta, e não espera o envio, para não revelar quem é cliente nem pelo tempo de resposta.
- **R-010.2 — Link.** Se a conta existe, o sistema envia um link com token aleatório de 32 bytes. O
  token vale 1 hora e para um único uso (decisão 3). Um novo pedido invalida o link anterior.
  A saudação usa só o primeiro nome, e apenas se tiver só letras, hífen ou apóstrofo; senão, "Olá!".
  Sem isso, alguém criaria uma conta com o e-mail de outra pessoa e mandaria um link no campo nome.
- **R-010.3 — Guarda do token.** O banco guarda só o hash SHA-256 do token. No link, o token vai
  depois do `#` (`/redefinir-senha#token=…`), parte que o navegador não envia ao servidor.
- **R-010.4 — Endereço do link.** Montado com o endereço configurado em `APP_BASE_URL`, nunca com o
  cabeçalho `Host` da requisição (que pode ser forjado para desviar o token).
- **R-010.5 — Nova senha.** Mesma regra do cadastro: de 8 a 64 caracteres, até 72 bytes em
  UTF-8 (limite do BCrypt; letra acentuada ocupa 2). Senha inválida não consome o link. Redefinir não faz login: o locador entra com a senha nova (decisão 4).

### Trocar a senha logado

- **R-010.6 — Senha atual.** A troca exige a senha atual e a nova, que segue a regra do cadastro.
  Senha atual errada conta no limite da R-010.9, por e-mail.

### Nas duas situações

- **R-010.7 — Outras sessões.** Redefinir encerra todas as sessões da conta; trocar logado encerra
  todas menos a atual. Um link de redefinição pendente também deixa de valer.
- **R-010.8 — Aviso.** Depois da mudança, o locador recebe o e-mail "Sua senha foi alterada". Falha
  no envio do aviso não desfaz a mudança.

### Limites de uso

- **R-010.9 — Por e-mail.** Login: continua em 5 senhas erradas em 15 minutos. Pedido de link: até 3
  por hora; acima disso a resposta é a mesma da R-010.1, mas nada é enviado e o último link continua
  valendo. Redefinir a senha zera o bloqueio de login do e-mail.
- **R-010.10 — Por IP** (decisão 5). Acima do limite, responde 429:

  | Ação | Limite por IP |
  |---|---|
  | Login com senha errada | 30 em 15 minutos |
  | Cadastro (contas criadas) | 10 por hora |
  | Pedido de link | 10 por hora |
  | Redefinição com link inválido | 10 por hora |

- **R-010.11 — IP real.** Atrás do Fly.io, o IP vem do cabeçalho `Fly-Client-IP`; em desenvolvimento,
  da conexão. Pegar o IP do proxy por engano bloquearia todos os clientes juntos, então isto precisa
  ser conferido em homologação antes do lançamento. No IPv6, conta a rede /64, porque cada cliente
  recebe uma inteira. Conexões do próprio computador (loopback) não contam: em desenvolvimento e nos
  testes de tela, todas as contas saem do mesmo endereço.
- **R-010.12 — Contadores em memória**, como o limite atual (uma instância só). Reiniciar o backend
  os zera. Registros vencidos são descartados, para a memória não crescer sem fim.

### Envio de e-mail

- **R-010.13 — Canal.** SMTP pelo suporte de e-mail do Spring, com o provedor definido só por
  configuração (decisão 1). Em desenvolvimento e no CI, o Mailpit captura as mensagens, sem enviar
  nada de verdade.
- **R-010.14 — Depois de gravar.** O e-mail sai em segundo plano, só depois que a transação é
  confirmada.
- **R-010.15 — Logs.** Falha de envio é registrada com o tipo do e-mail e o id do locador, sem
  endereço, token ou conteúdo.

## Dados

Migração `V8__create_password_reset_tokens.sql`:

| Coluna | Tipo | Observação |
|---|---|---|
| `owner_id` | `bigint` | chave primária e FK para `owners`: no máximo um link por conta |
| `token_hash` | `varchar(64)` | obrigatório, único; SHA-256 em hexadecimal |
| `expires_at` | `timestamptz` | obrigatório |

Pedir novo link substitui a linha; usar o link a apaga, na mesma transação da troca da senha.

Dependência nova: `spring-boot-starter-mail`. Variáveis novas:

| Variável | Uso | Desenvolvimento |
|---|---|---|
| `APP_BASE_URL` | endereço dos links | `http://localhost:4200` |
| `MAIL_FROM` | remetente | `zéAluguel <nao-responda@zealuguel.com.br>` |
| `SMTP_HOST`, `SMTP_PORT` | servidor | Mailpit, `localhost:1025` |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | credenciais (segredos no Fly.io) | vazias |
| `CLIENT_IP_HEADER` | cabeçalho com o IP do cliente; `Fly-Client-IP` nos `fly*.toml` | vazia |
| `SMTP_STARTTLS_REQUIRED` | recusa enviar sem criptografia; `true` na imagem de produção | `false` |

O `docker-compose.yml` ganha o Mailpit, com a caixa de entrada em `http://localhost:8025`.

## API

| Método | Rota | Corpo | Respostas |
|---|---|---|---|
| `POST` | `/api/v1/auth/forgot-password` | `{ email }` | 202 sem corpo, 400, 429 |
| `POST` | `/api/v1/auth/reset-password` | `{ token, newPassword }` | 204, 400, 429 |
| `PUT` | `/api/v1/owners/me/password` | `{ currentPassword, newPassword }` | 204, 400, 401 (sem sessão), 429 |

As duas primeiras são públicas, com CSRF como as demais. `login` e `signup` passam a responder 429
também pelo limite por IP.

| Código | HTTP | Mensagem |
|---|---|---|
| `INVALID_RESET_TOKEN` | 400 | Este link não é válido ou já venceu. Peça um novo. |
| `WRONG_PASSWORD` | 400 | A senha atual está incorreta. |
| `TOO_MANY_LOGIN_ATTEMPTS` | 429 | Muitas tentativas. Aguarde alguns minutos e tente de novo. |
| `TOO_MANY_REQUESTS` | 429 | Muitas tentativas. Aguarde um pouco e tente de novo. |

`INVALID_RESET_TOKEN` não distingue link inexistente, vencido ou já usado. `WRONG_PASSWORD` não usa
401 porque o frontend trata 401 como sessão expirada.

## Telas

- **Entrar:** link "Esqueci minha senha" abaixo do campo de senha.
- **`/esqueci-senha`:** campo "E-mail" e botão "Enviar link". Depois do envio: "Se houver uma conta
  com este e-mail, você vai receber um link para criar uma nova senha. Ele vale por 1 hora. Confira
  também o spam." Link "Voltar para entrar".
- **`/redefinir-senha`:** abre com ou sem sessão.
  - Campo "Nova senha" e botão "Salvar nova senha". O token sai da barra de endereços ao abrir.
  - Sucesso: vai para `/entrar` com "Senha alterada. Entre com a nova senha."
  - Link inválido ou sem token: mostra a mensagem de erro e o botão "Pedir novo link".
- **Meus dados:** seção "Trocar senha", separada do formulário atual, com "Senha atual", "Nova senha"
  e o botão "Trocar senha". Sucesso: "Senha alterada." e os campos são limpos.

E-mails, em texto simples e HTML sem imagens:

| Assunto | Conteúdo |
|---|---|
| Crie uma nova senha no zéAluguel | Saudação com o primeiro nome (R-010.2), link, validade de 1 hora e "Se não foi você, ignore este e-mail: sua senha continua a mesma." |
| Sua senha foi alterada | Data e hora (America/Sao_Paulo) e "Se não foi você, crie uma nova senha agora", com o link para `/esqueci-senha` |

## Critérios de aceite

Backend (os testes usam o relógio fixo e um envio de e-mail falso):

- **CA-010.1** — Dada uma conta, quando se pede o link, então responde 202 e sai um e-mail para o
  locador com link iniciado por `APP_BASE_URL`, mesmo com outro `Host` na requisição.
- **CA-010.2** — Dado um e-mail sem conta, quando se pede o link, então a resposta é idêntica à do
  CA-010.1 e nenhum e-mail sai.
- **CA-010.3** — Dado um link válido, quando se redefine a senha, então a nova entra e a antiga não.
- **CA-010.4** — Dado um link já usado, vencido (mais de 1 hora), substituído por outro ou
  inexistente, quando se redefine, então responde 400 `INVALID_RESET_TOKEN` e a senha não muda.
- **CA-010.5** — Dado um link válido, quando a nova senha tem menos de 8 ou mais de 64 caracteres,
  ou mais de 72 bytes, então responde 400 e o link continua valendo.
- **CA-010.6** — Dado um pedido de link, então o banco contém o hash e não o token.
- **CA-010.7** — Dadas duas sessões abertas, quando a senha é redefinida pelo link, então as duas
  passam a responder 401.
- **CA-010.8** — Dadas duas sessões abertas, quando a senha é trocada em uma, então essa continua e
  a outra responde 401; um link pendente deixa de valer.
- **CA-010.9** — Dada a senha atual errada, quando se tenta trocar, então responde 400
  `WRONG_PASSWORD` e nada muda; depois de 5 erros em 15 minutos, 429. Sem sessão, 401.
- **CA-010.10** — Dada uma redefinição ou troca concluída, então sai o e-mail "Sua senha foi
  alterada"; se o envio falhar, a senha nova continua valendo.
- **CA-010.11** — Dados 3 pedidos de link na mesma hora para o mesmo e-mail, quando se faz o quarto,
  então responde 202, nenhum e-mail sai e o terceiro link continua valendo.
- **CA-010.12** — Dado um IP que atingiu um limite da R-010.10, quando tenta de novo, então responde
  429; outro IP não é afetado, e o limite se libera passado o período. Vale para as quatro ações.
- **CA-010.13** — Dado o cabeçalho de IP configurado, quando duas requisições trazem valores
  diferentes nele, então contam como IPs diferentes; sem a configuração, o cabeçalho é ignorado.
- **CA-010.14** — Dado um e-mail bloqueado por senhas erradas, quando a senha é redefinida, então o
  login com a nova senha funciona na hora.
- **CA-010.15** — Dada uma falha no envio, então o log não contém o endereço nem o token.

Telas:

- **CA-010.16** — Em "Entrar", o visitante clica em "Esqueci minha senha", pede o link, abre o que
  chegou ao Mailpit, cria a nova senha e entra com ela.
- **CA-010.17** — `/redefinir-senha` sem token ou com link inválido mostra o erro e "Pedir novo link"
  leva a `/esqueci-senha`.
- **CA-010.18** — Em "Meus dados", o locador troca a senha, vê "Senha alterada." e continua logado;
  com a senha atual errada, vê a mensagem de erro.

## Para publicar

Passos manuais, fora do validador: criar a conta no provedor, validar `zealuguel.com.br` com os
registros DNS que ele pedir (SPF e DKIM) e um DMARC, definir as variáveis em homologação e produção,
e conferir em homologação a chegada do e-mail (Gmail e Outlook) e o IP real (R-010.11).

## Decisões

Respondidas em 2026-12-15 (todas as recomendações aprovadas):

1. Provedor: Resend, por SMTP; o código só conhece SMTP, e trocar depois é só configuração →
   R-010.13, Para publicar.
2. Sem confirmação do e-mail no cadastro, para não atrasar a primeira cobrança. Risco aceito: quem
   digitar o e-mail errado não recupera a senha sozinho → Fora do escopo.
3. Link vale 1 hora e para um único uso → R-010.2.
4. Redefinir não faz login; o locador entra com a senha nova → R-010.5.
5. Limites por IP da tabela, folgados porque clientes em rede de celular podem dividir o mesmo IP →
   R-010.10.

## Tarefas

- [x] **T-010.1** — Envio de e-mail: `spring-boot-starter-mail`, Mailpit no `docker-compose.yml`,
  variáveis novas (`application.yml`, `.env.sample`, `AGENTS.md`) e o serviço em `notification`, que
  envia em segundo plano depois da transação. Critérios: CA-010.15.
- [x] **T-010.2** — Pedido de link: migração V8, geração e hash do token, `forgot-password`, e-mail
  com o link e limite por e-mail. Critérios: CA-010.1, CA-010.2, CA-010.6, CA-010.11.
- [x] **T-010.3** — Redefinição: `reset-password` com uso único, fim do bloqueio de login e aviso de
  senha alterada. Critérios: CA-010.3, CA-010.4, CA-010.5, CA-010.14, CA-010.10 (redefinição).
- [x] **T-010.4** — Encerrar as sessões da conta, com opção de manter a atual, e usar na
  redefinição. Critérios: CA-010.7.
- [x] **T-010.5** — Troca logado: `PUT /owners/me/password`, com limite de erros, fim das outras
  sessões e do link pendente, e aviso. Critérios: CA-010.8, CA-010.9, CA-010.10 (troca).
- [x] **T-010.6** — Limites por IP nas quatro ações, cabeçalho de IP configurável (`Fly-Client-IP`
  nos dois `fly*.toml` do sistema) e descarte dos registros vencidos. Critérios: CA-010.12, CA-010.13.
- [x] **T-010.7** — Telas `/esqueci-senha` e `/redefinir-senha`, link em "Entrar" e Mailpit no CI
  para os testes de tela. Critérios: CA-010.16, CA-010.17.
- [x] **T-010.8** — Seção "Trocar senha" em "Meus dados". Critérios: CA-010.18.
- [x] **T-010.9** — Homologação: passos de "Para publicar". Pronta quando o link chega no Gmail e no
  Outlook, a senha é redefinida por ele e acessos de duas redes contam como IPs diferentes.

## Histórico

- 2026-12-15 — rascunho.
- 2026-12-15 — decisões respondidas; spec aprovada e dividida em 9 tarefas.
- 2026-12-15 — T-010.1 a T-010.8 implementadas; `scripts/validate-spec.sh 010` passa (18 critérios).
  As sessões abertas ficam em `auth/OwnerSessions`, e os limites por IP, em `auth/IpLimits`. A regra de
  senha nova é uma só (`owner/NewPassword`) e corrigiu o erro 500 do cadastro com mais de 72 bytes.
- 2026-12-15 — homologação concluída (T-010.9): os e-mails chegaram no Gmail e no Outlook, e acessos de
  duas redes contaram como IPs diferentes, mesmo forjando os cabeçalhos. No Outlook, a mensagem de
  troca de senha caiu no spam; conferir de novo antes do lançamento.
