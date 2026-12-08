# Spec 004 — Contratos de locação

- **Status:** Implementada
- **Item do escopo:** v0, item 4 do `AGENTS.md`
- **Depende de:** imóveis (`property`), inquilinos (`tenant`)
- **É base para:** 005 — parcelas (geração automática); v1 — reajuste, portal do inquilino

## Objetivo

Registrar o contrato de locação que liga um imóvel a um inquilino, com o valor, o dia de vencimento,
o prazo e as regras de reajuste, multa e juros. É a partir do contrato que as parcelas são geradas
(spec 005) e que o reajuste anual acontece (v1).

## Fora do escopo

- **Upload do PDF do contrato** — spec 004b, quando for decidido onde guardar os arquivos.
- **Geração das parcelas** — spec 005. Esta spec só define os dados de que ela precisa.
- **Reajuste automático** — v1 (item 12). Aqui só se registra o índice escolhido.
- **Garantia** (caução, fiador, seguro-fiança), renovação, aditivos, vários inquilinos no mesmo
  contrato e assinatura digital.

## Regras de negócio

- **R-004.1 — Posse.** O contrato pertence ao locador autenticado. Imóvel e inquilino têm de ser do
  mesmo locador; os de outro locador são tratados como inexistentes (404), como em todo o sistema.
- **R-004.2 — Imóvel e inquilino ativos.** Só se cria contrato com imóvel e inquilino ativos (não
  arquivados).
- **R-004.3 — Imóvel e inquilino não mudam.** Depois de criado, o contrato não troca de imóvel nem de
  inquilino: isso é outro contrato (encerrar este e criar um novo).
- **R-004.4 — Valor do aluguel.** Obrigatório, maior que zero, até 2 casas decimais
  (`numeric(12,2)`, `BigDecimal`).
- **R-004.5 — Dia de vencimento.** Obrigatório, de 1 a 31. Em meses sem esse dia, a parcela vence no
  último dia do mês (regra aplicada na spec 005).
- **R-004.6 — Início e prazo.** Data de início obrigatória; prazo obrigatório, em meses, de 1 a 120.
  O **término** é calculado: início + prazo em meses − 1 dia, usando o último dia do mês quando o
  dia não existir (ex.: 15/01/2027 por 30 meses → 14/07/2029).
- **R-004.7 — Índice de reajuste.** Obrigatório: `IPCA`, `IGPM` ou `NONE` (sem reajuste).
- **R-004.8 — Multa e juros por atraso.** Percentuais de 0 a 100, até 2 casas decimais. A multa é
  única; os juros são ao mês, cobrados pro rata dia (cálculo na spec de cobrança). O sistema não
  presume valores: os campos são opcionais e vêm vazios, com a dica "use os percentuais do seu
  contrato".
- **R-004.9 — Edição.** Contrato ativo pode ter valor, dia de vencimento, início, prazo, índice,
  multa e juros alterados. O efeito nas parcelas já geradas é definido na spec 005.
- **R-004.10 — Encerramento.** O locador encerra o contrato informando a data de encerramento
  (status `ENDED`), que não pode ser anterior ao início. Contrato encerrado não pode ser editado nem
  reaberto. O que acontece com as parcelas futuras fica na spec 005.
- **R-004.11 — Um contrato ativo por imóvel.** Um imóvel tem no máximo um contrato `ACTIVE`. Quem
  aluga quartos ou kitnets cadastra cada unidade como um imóvel. Garantido também no banco (índice
  único parcial).
- **R-004.12 — Arquivar com contrato ativo.** Imóvel ou inquilino com contrato ativo não pode ser
  arquivado.
- **R-004.13 — Condomínio e IPTU na cobrança.** O contrato tem duas opções, "cobrar o condomínio
  junto" e "cobrar o IPTU junto", desmarcadas por padrão. A parcela (spec 005) soma ao aluguel o
  que estiver marcado, com os valores do imóvel no momento da geração.
- **R-004.14 — Contrato em andamento.** A data de início pode estar no passado (o caso mais comum
  no primeiro uso). A spec 005 gera parcelas só a partir do mês atual.
- **R-004.15 — Sugestões do formulário.** O prazo vem preenchido com 30 meses; o índice de reajuste
  vem sem seleção, para o locador escolher.

## Dados

Tabela `leases` (migração `V4__create_leases.sql`):

| Coluna | Tipo | Obrigatório | Observação |
|---|---|---|---|
| `id` | `bigint` identity | sim | |
| `owner_id` | `bigint` FK `owners` | sim | índice |
| `property_id` | `bigint` FK `properties` | sim | índice |
| `tenant_id` | `bigint` FK `tenants` | sim | índice |
| `rent_amount` | `numeric(12,2)` | sim | > 0 |
| `due_day` | `smallint` | sim | 1–31 |
| `start_date` | `date` | sim | |
| `duration_months` | `smallint` | sim | 1–120 |
| `adjustment_index` | `varchar(10)` | sim | `IPCA`, `IGPM`, `NONE` |
| `late_fee_pct` | `numeric(5,2)` | não | 0–100 |
| `monthly_interest_pct` | `numeric(5,2)` | não | 0–100 |
| `status` | `varchar(10)` | sim | `ACTIVE`, `ENDED` |
| `charge_condo` | `boolean` | sim | padrão `false` (R-004.13) |
| `charge_iptu` | `boolean` | sim | padrão `false` (R-004.13) |
| `ended_on` | `date` | não | preenchido ao encerrar |
| `created_at` | `timestamptz` | sim | |

Índice único parcial em `property_id` onde `status = 'ACTIVE'` (R-004.11).
Ficam para depois, como no modelo do `AGENTS.md`: `document_id` (spec 004b) e `portal_token` (v1).

## API

| Método | Rota | Corpo / parâmetros | Respostas |
|---|---|---|---|
| `GET` | `/api/v1/leases` | `?status=ACTIVE` (padrão) ou `ENDED` | 200 lista |
| `GET` | `/api/v1/leases/{id}` | | 200, 404 |
| `POST` | `/api/v1/leases` | `propertyId`, `tenantId`, `rentAmount`, `dueDay`, `startDate`, `durationMonths`, `adjustmentIndex`, `lateFeePct?`, `monthlyInterestPct?`, `chargeCondo`, `chargeIptu` | 201 + `Location`, 400, 404, 409 |
| `PUT` | `/api/v1/leases/{id}` | os mesmos, **sem** `propertyId` e `tenantId` | 200, 400, 404, 409 |
| `POST` | `/api/v1/leases/{id}/end` | `endedOn` | 200, 400, 404, 409 |

A resposta traz o contrato com `endDate` calculado e os resumos `property { id, title }` e
`tenant { id, name }`, para a lista não precisar de outras chamadas.

Erros (`code` do ProblemDetail):

| Código | HTTP | Mensagem |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Verifique os campos informados. (com `errors` por campo) |
| `PROPERTY_NOT_FOUND` / `TENANT_NOT_FOUND` / `LEASE_NOT_FOUND` | 404 | … não encontrado. |
| `PROPERTY_ARCHIVED` / `TENANT_ARCHIVED` | 400 | Este imóvel / inquilino está arquivado. |
| `INVALID_END_DATE` | 400 | A data de encerramento não pode ser anterior ao início do contrato. |
| `LEASE_ENDED` | 409 | Este contrato já foi encerrado. |
| `PROPERTY_HAS_ACTIVE_LEASE` | 409 | Este imóvel já tem um contrato ativo. |
| `HAS_ACTIVE_LEASE` | 409 | Encerre o contrato ativo antes de arquivar. |

## Telas

- **Menu:** novo item "Contratos".
- **Lista `/contratos`:** filtro Ativos / Encerrados. Cada contrato mostra o imóvel, o inquilino, o
  valor em R$, "vence todo dia N", o período (início – término) e o índice. Ações: Editar e
  Encerrar (pede a data). Sem contratos: convite para cadastrar.
- **Formulário `/contratos/novo` e `/contratos/:id`:**
  - Imóvel e inquilino: listas com os ativos. Sem nenhum ativo, o formulário avisa e leva ao
    cadastro. Na edição, aparecem só como texto (R-004.3).
  - Valor do aluguel (aceita `1.234,56`), dia de vencimento, data de início, prazo em meses.
  - Abaixo do prazo: "Termina em dd/mm/aaaa", atualizado enquanto o locador digita.
  - Índice de reajuste (sem seleção inicial); multa (%) e juros ao mês (%), vazios, com a dica
    "use os percentuais do seu contrato".
  - Opções "Cobrar o condomínio junto" e "Cobrar o IPTU junto", desmarcadas.
  - O prazo vem com 30 meses.
- **Início:** depois de imóvel e inquilino cadastrados, o próximo passo sugerido é o contrato.

## Critérios de aceite

Backend (API e regras):

- **CA-004.1** — Dado um imóvel e um inquilino ativos do locador, quando ele cria um contrato com
  todos os campos válidos, então recebe 201 com o contrato `ACTIVE`, o `endDate` calculado e os
  resumos de imóvel e inquilino, e o contrato aparece em `GET /leases`.
- **CA-004.2** — Quando o valor é zero ou negativo, o dia de vencimento é 0 ou 32, o prazo é 0 ou
  121, ou falta o índice ou a data de início, então recebe 400 com o erro em cada campo. Data de
  início no passado é aceita (R-004.14).
- **CA-004.3** — Quando o imóvel ou o inquilino é de outro locador, então recebe 404 e nenhum
  contrato é criado.
- **CA-004.4** — Quando o imóvel ou o inquilino está arquivado, então recebe 400
  (`PROPERTY_ARCHIVED` / `TENANT_ARCHIVED`).
- **CA-004.5** — Dado um contrato de outro locador, quando o locador tenta ver, editar ou encerrar,
  então recebe 404; e a lista nunca mostra contratos de outro locador.
- **CA-004.6** — O término é início + prazo − 1 dia: 15/01/2027 + 30 meses → 14/07/2029;
  31/01/2027 + 1 mês → 27/02/2027; 01/03/2027 + 12 meses → 29/02/2028. (teste unitário)
- **CA-004.7** — Quando o locador edita valor, dia, início, prazo, índice, multa e juros de um
  contrato ativo, então os novos valores são salvos; imóvel e inquilino não mudam.
- **CA-004.8** — Quando o locador encerra um contrato com uma data, então ele passa a `ENDED` com
  `endedOn`, sai da lista de ativos e aparece na de encerrados; editar ou encerrar de novo devolve
  409 `LEASE_ENDED`. Data de encerramento anterior ao início recebe 400.
- **CA-004.9** — Multa e juros aceitam vazio, 0 e até 100 com 2 casas; recusam negativo, acima de
  100 e mais de 2 casas.
- **CA-004.10** — Dado um imóvel com contrato ativo, quando se cria outro contrato para
  ele, então recebe 409 `PROPERTY_HAS_ACTIVE_LEASE`; depois de encerrar o primeiro, o novo é aceito.
- **CA-004.11** — Dado um imóvel ou inquilino com contrato ativo, quando o locador tenta
  arquivá-lo, então recebe 409 `HAS_ACTIVE_LEASE`.
- **CA-004.12** — Sem sessão, todas as rotas de contrato respondem 401.
- **CA-004.18** — As opções de condomínio e IPTU são `false` quando não enviadas e são salvas e
  devolvidas quando marcadas.

Telas:

- **CA-004.13** — Dado um imóvel e um inquilino cadastrados, quando o locador preenche o formulário
  e salva, então volta para a lista e vê o contrato com imóvel, inquilino, "R$ 1.500,00", "vence
  todo dia 10" e o período.
- **CA-004.14** — Quando o locador informa início e prazo, então o formulário mostra "Termina em"
  com a data calculada, antes de salvar. O prazo vem com 30 meses.
- **CA-004.15** — Quando o locador salva o formulário vazio, então vê as mensagens de cada campo
  obrigatório e nada é enviado.
- **CA-004.16** — Dado que o locador não tem imóvel ou inquilino ativo, quando abre o formulário,
  então vê o aviso com o link para cadastrar o que falta.
- **CA-004.17** — Quando o locador encerra um contrato pela lista, informando a data, então ele
  some de Ativos e aparece em Encerrados.

## Decisões

Respondidas em 2026-12-08 (todas as recomendações aprovadas):

1. Valor cobrado: opções "cobrar condomínio junto" e "cobrar IPTU junto", desmarcadas → R-004.13.
2. Um contrato ativo por imóvel → R-004.11.
3. Contrato em andamento é aceito; parcelas a partir do mês atual (spec 005) → R-004.14.
4. Multa e juros opcionais e vazios, com dica → R-004.8.
5. Índice obrigatório, sem pré-seleção → R-004.7, R-004.15.
6. Prazo sugerido de 30 meses → R-004.15.
7. Encerrar contrato entra no v0, só com a data → R-004.10.
8. Bloquear arquivamento com contrato ativo → R-004.12.
9. Garantia fora do v0 → Fora do escopo.

## Histórico

- 2026-12-08 — rascunho.
- 2026-12-08 — decisões respondidas; spec aprovada.
- 2026-12-08 — implementada; `scripts/validate-spec.sh 004` passa (18 critérios).
