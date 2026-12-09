# Spec 005 — Parcelas (geração automática)

- **Status:** Rascunho (aguardando as decisões em aberto)
- **Item do escopo:** v0, item 5 do `AGENTS.md`
- **Depende de:** 004 — contratos
- **É base para:** 006 — Pix; 007 — baixa manual; 008 — painel; v1 — lembretes, reajuste, Carnê-Leão

## Objetivo

Transformar o contrato em uma agenda de cobranças: cada mês do contrato vira uma parcela com
valor e data de vencimento, sem o locador digitar nada. As parcelas são criadas ao salvar o
contrato e um job diário mantém sempre os próximos 12 meses gerados, até o fim do prazo.

## Fora do escopo

- **Pix da parcela** — spec 006.
- **Marcar como paga** (data e valor recebido) — spec 007. Aqui a parcela só nasce `PENDING`.
- **Painel** (recebido no mês, em atraso, próximos vencimentos) — spec 008.
- **Multa e juros em atraso** — calculados para exibição na cobrança (spec 006/007), não gravados.
- **Reajuste anual** — v1. Esta spec só garante que parcelas futuras possam ser recalculadas.
- **Editar ou cancelar uma parcela avulsa**, parcela extra (ex.: conta de água), pagamento
  parcial e cobrança proporcional (ver decisão 2).

## Regras de negócio

- **R-005.1 — Um período por mês de contrato.** O contrato de N meses tem N períodos. O período
  *k* (0, 1, …, N−1) vai de início + *k* meses até início + *k*+1 meses − 1 dia (mesma conta do
  término na R-004.6). O último período termina exatamente no término do contrato.
- **R-005.2 — Uma parcela por período.** A **competência** (`reference_month`) é o mês em que o
  período começa, gravada como o dia 1 desse mês. Nunca há duas parcelas do mesmo contrato com a
  mesma competência (índice único `lease_id, reference_month`).
- **R-005.3 — Vencimento.** Depende da decisão 1. Proposta: a parcela vence no `due_day` do mês
  **seguinte** à competência (aluguel pago depois do mês de uso). Se o dia não existir no mês,
  vence no último dia (ex.: dia 31 em fevereiro → 28 ou 29).
- **R-005.4 — Valor.** Valor = aluguel do contrato + condomínio do imóvel (se `charge_condo`) +
  IPTU do imóvel (se `charge_iptu`); valor do imóvel vazio conta como zero. Os três componentes
  ficam gravados na parcela, além do total (decisão 4).
- **R-005.5 — Janela de 12 meses.** Existem sempre as parcelas com vencimento entre o dia 1 do mês
  atual e o último dia do 11º mês seguinte (12 meses de vencimentos, contando o atual), limitadas
  ao prazo do contrato. "Hoje" é a data em America/Sao_Paulo.
- **R-005.6 — Contrato em andamento.** Parcelas com vencimento antes do mês atual não são criadas
  (decisão 3, que aplica a R-004.14).
- **R-005.7 — Quando gerar.** Ao criar o contrato (na mesma transação) e no job diário, às 06:00
  America/Sao_Paulo, para todos os contratos `ACTIVE`. A geração é idempotente: rodar de novo não
  cria nem altera nada.
- **R-005.8 — Edição do contrato.** Ao editar valor, dia, início, prazo ou as opções de
  condomínio/IPTU, as parcelas `PENDING` com vencimento a partir de hoje são recalculadas (valor e
  vencimento); as que deixarem de existir no novo prazo são canceladas. Parcelas `PAID` e parcelas
  em atraso não mudam (decisão 5).
- **R-005.9 — Mudança no imóvel.** Ao mudar condomínio ou IPTU do imóvel, vale o mesmo recálculo
  da R-005.8 para o contrato ativo dele (decisão 6).
- **R-005.10 — Encerramento.** Ao encerrar o contrato, as parcelas `PENDING` cujo **período
  começa depois** da data de encerramento passam a `CANCELED`. As demais continuam devidas, inclusive
  a do último mês usado, que vence depois do encerramento (R-005.3). O job ignora contratos `ENDED`
  (decisão 7).
- **R-005.11 — Atraso.** Calculado na consulta, como no `AGENTS.md`: `PENDING` com vencimento
  antes de hoje. Não existe status `OVERDUE` no banco.
- **R-005.12 — Posse.** Parcela pertence ao locador do contrato (`owner_id`); de outro locador
  responde 404.

### Exemplo

Contrato com início em 15/01/2027, 30 meses, dia de vencimento 10, aluguel R$ 1.500, condomínio
R$ 420 cobrado junto; hoje = 08/12/2026:

| Período | Competência | Vencimento | Valor |
|---|---|---|---|
| 15/01/2027 – 14/02/2027 | 01/2027 | 10/02/2027 | R$ 1.920,00 |
| 15/02/2027 – 14/03/2027 | 02/2027 | 10/03/2027 | R$ 1.920,00 |
| … | … | … | … |
| 15/06/2029 – 14/07/2029 | 06/2029 | 10/07/2029 | R$ 1.920,00 |

Ao salvar, são criadas as parcelas com vencimento até 30/11/2027 (dez/2026 a nov/2027): de
10/02/2027 a 10/11/2027, 10 parcelas. A cada mês, o job acrescenta a seguinte, até a 30ª.

## Dados

Tabela `charges` (migração `V5__create_charges.sql`):

| Coluna | Tipo | Obrigatório | Observação |
|---|---|---|---|
| `id` | `bigint` identity | sim | |
| `owner_id` | `bigint` FK `owners` | sim | índice |
| `lease_id` | `bigint` FK `leases` | sim | único com `reference_month` |
| `reference_month` | `date` | sim | sempre dia 1 |
| `period_start` / `period_end` | `date` | sim | R-005.1 |
| `due_date` | `date` | sim | índice com `owner_id` (painel, lembretes) |
| `rent_amount` | `numeric(12,2)` | sim | |
| `condo_amount` | `numeric(12,2)` | sim | 0 quando não cobrado |
| `iptu_amount` | `numeric(12,2)` | sim | 0 quando não cobrado |
| `amount` | `numeric(12,2)` | sim | soma dos três |
| `status` | `varchar(10)` | sim | `PENDING`, `PAID`, `CANCELED` |
| `paid_at` / `paid_amount` | `date` / `numeric(12,2)` | não | preenchidos na spec 007 |
| `created_at` | `timestamptz` | sim | |

## API

| Método | Rota | Parâmetros | Respostas |
|---|---|---|---|
| `GET` | `/api/v1/leases/{id}/charges` | | 200 lista em ordem de vencimento, 404 |

Cada parcela: `id`, `referenceMonth`, `periodStart`, `periodEnd`, `dueDate`, `rentAmount`,
`condoAmount`, `iptuAmount`, `amount`, `status` e `overdue` (calculado, R-005.11). A rota geral
`/api/v1/charges` (com filtros por período e situação) fica para o painel (spec 008).

## Telas

- **Lista de contratos:** cada contrato ganha a ação "Parcelas".
- **Parcelas do contrato `/contratos/:id/parcelas`:** cabeçalho com imóvel, inquilino e valor;
  tabela (no celular, cartões) com competência ("jan/2027"), vencimento, valor e situação:
  "A vencer", "Em atraso" (destacada), "Paga", "Cancelada". Quando o valor inclui condomínio ou
  IPTU, a parcela mostra a composição ("Aluguel R$ 1.500,00 + condomínio R$ 420,00").
- Aviso abaixo da lista: "Mostrando os próximos 12 meses. As parcelas seguintes são criadas
  automaticamente."

## Critérios de aceite

Regras (testes unitários do cálculo):

- **CA-005.1** — Contrato de 15/01/2027 por 30 meses gera 30 períodos; o primeiro é
  15/01/2027–14/02/2027 e o último 15/06/2029–14/07/2029.
- **CA-005.2** — Vencimento no dia do contrato, no mês seguinte à competência; dia 31 vence em
  28/02/2027 e em 29/02/2028; dia 30 vence em 30/04.
- **CA-005.3** — Valor soma aluguel, condomínio e IPTU só quando marcados; imóvel sem valor de
  condomínio ou IPTU soma zero.
- **CA-005.4** — Com hoje = 08/12/2026, a janela vai de 01/12/2026 a 30/11/2027; contrato iniciado
  em 2025 não gera parcelas vencidas antes de 01/12/2026.

Backend (integração):

- **CA-005.5** — Dado um contrato criado, então as parcelas da janela existem como `PENDING`, com
  competência, período, vencimento e componentes do valor (exemplo da seção de regras).
- **CA-005.6** — Quando o job roda num dia em que a janela avançou um mês, então cria só a parcela
  nova; rodar de novo no mesmo dia não cria nada.
- **CA-005.7** — O job não passa do prazo: contrato de 6 meses tem no máximo 6 parcelas, por mais
  que o job rode.
- **CA-005.8** — Quando o contrato é editado (valor, dia ou opções), então as parcelas `PENDING`
  a partir de hoje mudam; as em atraso não mudam.
- **CA-005.9** — Quando o prazo é reduzido na edição, então as parcelas futuras além do novo prazo
  ficam `CANCELED`.
- **CA-005.10** — Quando o condomínio do imóvel muda, então as parcelas futuras do contrato ativo
  que cobra condomínio são recalculadas.
- **CA-005.11** — Dado o contrato do exemplo encerrado em 30/06/2027, então a parcela do período
  15/06–14/07 (vence 10/07) continua `PENDING`, as de períodos a partir de 15/07 ficam `CANCELED`,
  e o job não cria novas.
- **CA-005.12** — Parcela `PENDING` com vencimento antes de hoje volta com `overdue = true`; as
  demais com `false`.
- **CA-005.13** — Parcelas de contrato de outro locador respondem 404; sem sessão, 401.
- **CA-005.14** — Não há duas parcelas com a mesma competência no mesmo contrato, mesmo com o job
  e a criação do contrato rodando na mesma hora (garantido pelo índice único).

Telas:

- **CA-005.15** — Dado um contrato, quando o locador clica em "Parcelas", então vê as parcelas com
  competência, vencimento, valor e "A vencer".
- **CA-005.16** — Parcela em atraso aparece como "Em atraso", em destaque; cancelada como
  "Cancelada".
- **CA-005.17** — Parcela com condomínio ou IPTU mostra a composição do valor.

Os testes usam um relógio fixo (bean `Clock` de teste) para controlar "hoje" e simular a passagem
dos dias no job.

## Decisões em aberto

1. **Vencimento: mês seguinte ou mesmo mês da competência?** No aluguel residencial o comum é
   pagar depois do mês de uso; pela Lei do Inquilinato (art. 20), em regra o locador não pode
   exigir aluguel antecipado (há exceções, como locação sem garantia). **Recomendação:** vencer no
   mês seguinte à competência, sem opção no contrato por enquanto. *Não é orientação jurídica.*
2. **Primeiro e último mês proporcionais?** **Recomendação:** não. Os períodos acompanham a data
   de início (R-005.1), então todo período tem um mês cheio e o valor é sempre integral. O
   encerramento antecipado não gera proporcional; se precisar, o locador ajusta na baixa (spec 007).
3. **Contrato em andamento:** confirmar a interpretação da decisão 3 da spec 004 — não criar
   parcelas vencidas antes do mês atual (nem como histórico já pago). **Recomendação:** sim; o
   histórico anterior fica fora do sistema.
4. **Gravar a composição (aluguel, condomínio, IPTU) ou só o total?** **Recomendação:** gravar os
   três. Custa três colunas e serve ao recibo (v1) e ao Carnê-Leão, em que condomínio e IPTU
   repassados em geral não são receita de aluguel.
5. **Editar o contrato muda quais parcelas?** **Recomendação:** só `PENDING` com vencimento a
   partir de hoje. Em atraso e pagas ficam como estão (o valor devido não muda depois de vencido).
6. **Mudar condomínio/IPTU do imóvel recalcula as parcelas futuras?** **Recomendação:** sim, pela
   mesma regra da decisão 5; senão a cobrança fica desatualizada até o fim da janela de 12 meses.
7. **Encerramento: quais parcelas cancelar?** Como a parcela vence depois do mês de uso
   (decisão 1), cancelar "tudo que vence depois do encerramento" cancelaria o último mês usado.
   **Recomendação:** cancelar as parcelas cujo período começa depois da data de encerramento. Ex.:
   encerrado em 30/06/2027, o período 15/06–14/07 já tinha começado e continua devido (valor
   integral, decisão 2); a partir de 15/07, cancelado.
8. **Onde ver as parcelas no v0?** **Recomendação:** página por contrato (`/contratos/:id/parcelas`).
   A visão geral de todos os contratos fica no painel (spec 008).

## Histórico

- 2026-12-09 — rascunho.
