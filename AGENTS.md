# AGENTS.md — Gestão de aluguéis para o pequeno locador

## Visão do produto

SaaS web para o **pequeno locador pessoa física (1 a 10 imóveis)** que administra os próprios
aluguéis sem imobiliária. O concorrente real é a planilha + WhatsApp + extrato do banco.

Proposta de valor: **cadastrar → cobrar → saber quem pagou → reajustar → declarar**, com o mínimo
de esforço. Meta de onboarding: do cadastro à primeira cobrança enviada em menos de 5 minutos.

Referência de mercado: Rentos (rentos.com.br). Inspiração de funcionalidades apenas — nome,
textos, identidade visual e modelos de contrato devem ser próprios.

Diferenciais iniciais:
- **Uso privado** (decidido em 2026-12-21, spec 013): só o dono e amigos convidados, grátis, sem lançamento
  público, planos ou divulgação. Criar conta exige o código `SIGNUP_CODE`. Limite de imóveis: `PROPERTY_LIMIT`
  (10 no Fly.io).
- Simplicidade radical: poucas telas, poucos campos obrigatórios.
- Ferramentas gratuitas para atrair tráfego (calculadora de reajuste etc.) — pós-MVP.

## Contexto do desenvolvedor

- Um desenvolvedor, ~8 horas por semana (1–2 h/dia).
- Experiência: Java, Angular, PostgreSQL.
- Prioridade: entregar valor pequeno e frequente. Evitar abstrações prematuras.

## Escopo

### v0 — "dá para usar" (meta: ~8 semanas, ~64 h)
1. Autenticação (e-mail + senha), cadastro do locador com chave Pix.
2. Imóveis: endereço, tipo, valor de IPTU/condomínio (opcionais).
3. Inquilinos: nome, CPF, e-mail, telefone.
4. Contratos: imóvel, inquilino, valor, dia de vencimento, data de início, prazo (meses),
   índice de reajuste (IPCA | IGPM | NENHUM), multa e juros por atraso, upload do PDF.
5. Parcelas (charges) geradas automaticamente ao salvar o contrato (próximos 12 meses); o job
   diário mantém sempre 12 meses à frente até o fim do prazo do contrato.
6. Pix estático (BR Code / copia e cola + QR Code) com a chave do próprio locador e o valor da parcela.
7. Baixa manual: "marcar como paga" (data e valor recebido).
8. Painel: recebido no mês, em atraso, próximos vencimentos.

### v1 — "trabalha sozinho" (meta: +6 a 8 semanas)
9. Lembretes por e-mail: X dias antes, no dia e após atraso (job diário).
10. Botão "cobrar no WhatsApp" (link wa.me com mensagem pré-preenchida — sem API paga).
11. Portal do inquilino: link mágico (token), lista de parcelas, Pix, upload de comprovante,
    recibo em PDF, download do contrato.
12. Reajuste automático no aniversário do contrato usando índices do Banco Central (SGS).
13. Relatório mensal de recebimentos para o Carnê-Leão (PDF e CSV).
14. Card informativo "limite da reforma tributária" (IBS/CBS para PF).

### Fora do escopo (por enquanto)
Gateway de pagamento com baixa automática (Asaas/Efí/Iugu com subcontas), boleto, vistoria com
IA, análise de crédito, assinatura digital, assistente de WhatsApp, app nativo, multiusuário,
módulo para imobiliárias, DIMOB.

## Stack

- **Backend:** Java (LTS mais recente disponível) + Spring Boot (versão estável), Spring Web,
  Spring Data JPA, Spring Security, Bean Validation, Flyway.
- **Frontend:** Angular (versão estável), standalone components, Angular Material.
- **Banco:** PostgreSQL. Migrações somente via Flyway.
- **Jobs:** `@Scheduled` do Spring (um job diário às 06:00 America/Sao_Paulo). Migrar para
  Quartz/ShedLock só se houver mais de uma instância.
- **E-mail:** provedor SMTP/API (ex.: Resend ou Amazon SES).
- **PDF:** OpenPDF ou similar. **QR Code:** ZXing.
- **Deploy sugerido:** backend em Railway/Render/Fly.io, servindo também o build do Angular
  (mesmo domínio, exigido pela sessão por cookie); Postgres gerenciado (Neon/Supabase).

## Arquitetura

- **Monolito modular**, pacotes por funcionalidade (não por camada):
  `auth`, `owner`, `property`, `tenant`, `lease`, `charge`, `pix`, `payment`, `adjustment`,
  `notification`, `report`, `tenantportal`, `dashboard`, `document`, `shared`.
- API REST JSON sob `/api/v1`. Portal do inquilino sob `/api/v1/portal/{token}`.
- **Multi-tenant por `owner_id`:** toda entidade de negócio pertence a um locador. Toda consulta
  filtra por `owner_id` do usuário autenticado — nunca confiar em IDs vindos do cliente sem
  verificar a posse. Cobrir isso com testes. Repositórios buscam por `id` **e** `owner_id`
  (ex.: `findByIdAndOwnerId`); recurso de outro locador responde 404, sem revelar que existe.
- **Exclusão:** entidades referenciadas por outras (imóveis, inquilinos) são arquivadas
  (`active = false`), não apagadas.
- **Autenticação:** sessão por cookie (`HttpOnly`, `SameSite=Lax`, `Secure` em produção), sem JWT.
  CSRF ligado: o backend envia o cookie `XSRF-TOKEN` e o Angular devolve no cabeçalho
  `X-XSRF-TOKEN`. Frontend e API no mesmo domínio (em dev, via proxy do `ng serve`).

## Modelo de dados (inicial)

```
owners        (id, name, email, password_hash, cpf_encrypted, pix_key, pix_key_type, created_at)
properties    (id, owner_id, nickname, address..., type, iptu_amount, condo_amount, active)
tenants       (id, owner_id, name, cpf_encrypted, email, phone)
leases        (id, owner_id, property_id, tenant_id, rent_amount, due_day, start_date,
               duration_months, adjustment_index, late_fee_pct, monthly_interest_pct,
               charge_condo, charge_iptu, status [ACTIVE|ENDED], ended_on,
               document_id, portal_token)   -- detalhes em docs/specs/004-contratos.md
charges       (id, owner_id, lease_id, reference_month, period_start, period_end, due_date,
               rent_amount, condo_amount, iptu_amount, amount,
               status [PENDING|PAID|CANCELED], paid_at, paid_amount)   -- docs/specs/005-parcelas.md
payments      (id, owner_id, charge_id, amount, paid_at, method, proof_document_id, notes)  -- v1
adjustments   (id, owner_id, lease_id, applied_on, index, accumulated_pct, old_amount, new_amount)
documents     (id, owner_id, kind, filename, content_type, size_bytes, created_at)
document_contents (document_id, content bytea)   -- arquivo no Postgres; docs/specs/004b-pdf-contrato.md
```

## Regras de negócio

- **Dinheiro:** `BigDecimal` no Java, `numeric(12,2)` no banco. Nunca `double`.
- **Datas:** `LocalDate` para vencimentos; fuso de referência `America/Sao_Paulo`.
- **Vencimento:** se `due_day` não existir no mês (ex.: 31), usar o último dia do mês.
- **Atraso:** calculado na consulta, não gravado: parcela em atraso = `PENDING` com
  `due_date < hoje` (America/Sao_Paulo). Não existe status `OVERDUE` no banco.
- **Pagamento (v0):** a baixa manual grava `paid_at` e `paid_amount` na própria `charges`, que é a
  fonte da verdade. A tabela `payments` só entra no v1, com o upload de comprovante.
- **Multa e juros:** definidos por contrato; calculados apenas para exibição/cobrança
  (multa única + juros pro rata dia). O sistema não presume valores jurídicos padrão.
- **Reajuste:** anual, na data de aniversário do contrato, pelo índice acumulado dos 12 meses
  anteriores. Índice negativo: não reduzir por padrão (configurável). Registrar em `adjustments`
  e regerar parcelas futuras ainda não pagas. Sempre avisar o locador.
- **Índices (API SGS do Banco Central):**
  `https://api.bcb.gov.br/dados/serie/bcdata.sgs.{codigo}/dados?formato=json&dataInicial=dd/MM/aaaa&dataFinal=dd/MM/aaaa`
  — IPCA = 433, IGP-M = 189. Fazer cache local dos valores.
- **Pix estático:** gerar payload BR Code (EMV) com chave, nome, cidade, valor e txid;
  CRC16-CCITT ao final. Cobrir com testes contra payloads conhecidos.
- **Reforma tributária (card informativo):** PF passa a ser contribuinte de IBS/CBS se, no
  ano-calendário anterior, tiver mais de 3 imóveis alugados E receita de locação acima de
  R$ 240 mil (corrigido pelo IPCA); acima de R$ 288 mil enquadra no próprio ano. Exibir como
  informação, com aviso de que não é consultoria tributária.

## Segurança e LGPD

- CPF criptografado em repouso; mascarar em logs e respostas (`***.456.789-**`). Implementação:
  `shared/CpfCipher` (AES-256-GCM, chave em `CPF_ENCRYPTION_KEY`). A API nunca devolve o CPF inteiro.
  Em produção, guardar cópia segura da chave: perdê-la é perder os CPFs gravados.
- Senhas com BCrypt/Argon2. Rate limit em login e no portal do inquilino.
- Token do portal: aleatório (≥ 32 bytes), revogável, sem expor IDs sequenciais.
- Termos de uso e política de privacidade: `frontend/src/app/features/legal` (spec 012). Mudou um texto ou
  o tratamento de dados? Atualizar os textos e a versão (`legal-info.ts` e `owner/Terms.java`).
  **Antes do lançamento público:** CNPJ e demais marcadores "[a definir antes do lançamento]",
  revisão por advogado e registro de acessos por 6 meses (spec própria).
- Pedidos de titulares (acesso, cópia, exclusão): `docs/operacao/pedidos-de-titulares.md`. Tabela nova com
  dados do locador entra em `scripts/delete-owner.sql`.
- Nunca logar dados pessoais, chaves Pix ou tokens.

## Processo: specs antes do código (SDD)

- Toda funcionalidade nova começa por uma spec em `docs/specs/NNN-nome.md` (modelo e fluxo em
  `docs/specs/README.md`). Não implementar enquanto a spec tiver "Decisões em aberto" sem resposta.
- Spec aprovada, antes do código: quebrar a implementação em tarefas (`T-NNN.k`) na própria spec.
- Cada critério de aceite (`CA-NNN.k`) tem pelo menos um teste com o id no nome, escrito antes da
  implementação. Backend: `@Tag("spec-NNN")` na classe e `@DisplayName("CA-NNN.k: ...")`.
- Pronto = `scripts/validate-spec.sh NNN` passa (todos os critérios com teste e verdes).
- Mudou uma regra durante a implementação? Atualizar a spec no mesmo PR.

## Convenções

- Código, nomes de classes e colunas em **inglês**; textos de interface em **pt-BR**.
- DTOs separados das entidades JPA. Validação com Bean Validation nos DTOs.
- Testes: JUnit 5 + AssertJ; Testcontainers para Postgres nos testes de integração.
  Regras de negócio (vencimento, reajuste, juros, Pix) sempre com testes unitários.
- Commits pequenos, mensagens no imperativo.
- Antes de adicionar uma dependência ou abstração nova, perguntar se ela é necessária para o
  escopo atual.
- Skills em `.claude/skills/` (Angular, Spring Boot, Spring Security, testes) são referência de boas
  práticas. Em conflito entre as skills e este arquivo, vale este arquivo (ex.: não adotar meta de
  cobertura, Jacoco ou Instancio sem decisão explícita).

## Comandos

Estrutura: `backend/` (Spring Boot 4.2, Java 25), `frontend/` (Angular 22), `docker-compose.yml` (Postgres 18).

- Banco e e-mail locais: `docker compose up -d` (Postgres: db/usuário/senha `locafacil`, porta 5432;
  Mailpit: captura os e-mails, caixa de entrada em http://localhost:8025)
- Backend: `cd backend && ./mvnw spring-boot:run` (porta 8080; variáveis `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
  `CPF_ENCRYPTION_KEY`; código de convite do cadastro: `SIGNUP_CODE`, vazio = cadastro fechado; limite de imóveis ativos por locador: `PROPERTY_LIMIT`, padrão 1; e-mail: `APP_BASE_URL`, `MAIL_FROM`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`,
  `SMTP_PASSWORD`, `SMTP_STARTTLS_REQUIRED`, com padrões para o Mailpit; atrás de proxy: `CLIENT_IP_HEADER`). Em desenvolvimento, as variáveis ficam em `backend/.env` (fora do git): copie
  `backend/.env.sample` e gere a chave com `openssl rand -base64 32`. Sem a chave, o backend não sobe.
- Testes backend: `cd backend && ./mvnw test` (usa Testcontainers — precisa do Docker)
- Frontend: `cd frontend && npm start` (porta 4200; `/api` é redirecionado para 8080 via `proxy.conf.json`)
- Testes frontend: `cd frontend && npm run test:ci` (Vitest, execução única; `npm test` roda em modo watch)
- Build frontend: `cd frontend && npx ng build`
- Testes de tela: `cd frontend && npm run e2e` (Playwright; precisa do Postgres, do Mailpit e da `CPF_ENCRYPTION_KEY`;
  sobe backend e frontend se não estiverem rodando). Testes em `frontend/e2e/*.e2e.ts`.
- Imagem de produção: `docker build -t zealuguel .` na raiz (`Dockerfile`: build do Angular copiado para
  `classpath:/static` e servido pelo backend em `shared/SpaWebConfig`; testes não rodam no build, ficam no CI).
  Variáveis: as do backend; `SESSION_COOKIE_SECURE` e `SMTP_STARTTLS_REQUIRED` já vêm `true` na imagem.
- Fly.io: produção `fly deploy --ha=false` (`fly.toml`, app `zealuguel`); homologação
  `fly deploy -c fly.hml.toml --ha=false` (app `zealuguel-hml`, banco e segredos próprios); página
  "Em Construção" no lugar do sistema em produção: `fly deploy -c fly.maintenance.toml --ha=false` (`maintenance/`).
- Validar uma spec: `scripts/validate-spec.sh NNN [--skip-e2e]`.
- Lint frontend: `cd frontend && npm run lint` (ESLint com angular-eslint)
- Formatação frontend: `cd frontend && npm run format` (corrige) / `npm run format:check` (só verifica)
- Hook de pre-commit (Husky + lint-staged): ativado ao rodar `npm install` em `frontend/`. Nos arquivos
  do frontend que estão no commit, roda `eslint --fix` e `prettier --write`; erro de lint bloqueia o commit.
  O backend não tem hook.
- CI (`.github/workflows/ci.yml`): em cada PR e push na `main`, roda `./mvnw verify` no backend; lint,
  formatação, testes e build no frontend; e os testes de tela (Playwright, com Postgres de serviço).
