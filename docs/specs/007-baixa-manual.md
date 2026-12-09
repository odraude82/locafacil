# Spec 007 — Baixa manual (marcar parcela como paga)

- **Status:** Rascunho
- **Item do escopo:** v0, item 7 do `AGENTS.md`
- **Depende de:** 004 — contratos (multa e juros); 005 — parcelas; 006 — Pix
- **É base para:** 008 — painel (recebido no mês); v1 — portal do inquilino (recibo), Carnê-Leão

## Objetivo

O locador vê o Pix cair no extrato e registra no sistema que a parcela foi paga, com a data e o
valor recebido. É o que faz a parcela sair de "A vencer"/"Em atraso" e o que alimenta o painel
("recebido no mês") e, no v1, o recibo e o relatório do Carnê-Leão.

## Fora do escopo

- **Baixa automática** (conciliação com o banco ou gateway): fora do escopo do produto por enquanto.
- **Tabela `payments`, forma de pagamento e comprovante**: entram no v1, com o portal do inquilino
  (`AGENTS.md`, regra "Pagamento (v0)"). Aqui a baixa fica na própria `charges`.
- **Pagamento parcial** (várias baixas na mesma parcela, saldo devedor): ver decisão 2.
- **Recibo em PDF** e **aviso ao inquilino**: v1 (portal e lembretes).
- **Vencimento em fim de semana ou feriado** prorrogado para o dia útil seguinte: ver decisão 5.

## Regras de negócio

- **R-007.1 — Quais parcelas.** Só parcela `PENDING` (a vencer ou em atraso) pode ser marcada
  como paga, inclusive de contrato encerrado. Parcela `PAID` ou `CANCELED` responde 409.
- **R-007.2 — Dados da baixa.** Data do pagamento (`paid_at`) e valor recebido (`paid_amount`),
  ambos obrigatórios. A parcela passa a `PAID`.
- **R-007.3 — Data do pagamento.** Sugerida como hoje (America/Sao_Paulo). Não pode ser futura.
  Pode ser anterior ao vencimento (pagamento adiantado).
- **R-007.4 — Valor recebido.** Maior que zero, até 2 casas decimais. Sugerido como o valor da
  parcela, ou o valor com multa e juros quando a data é posterior ao vencimento (R-007.5). Valor
  diferente do sugerido é aceito e a parcela fica `PAID` do mesmo jeito (decisão 2).
- **R-007.5 — Multa e juros.** Só quando a data do pagamento é posterior ao vencimento, sobre o
  valor da parcela (`amount`), com os percentuais do contrato (vazio conta como zero):
  - multa = `amount × late_fee_pct / 100` (uma vez);
  - juros = `amount × monthly_interest_pct / 100 × dias / 30`, onde *dias* = dias corridos entre o
    vencimento e o pagamento (juros simples pro rata dia, mês de 30 dias);
  - cada valor arredondado para centavos (meio para cima); total = `amount` + multa + juros.

  É só sugestão e exibição: nada disso é gravado, e o locador pode receber outro valor
  (`AGENTS.md`: "o sistema não presume valores jurídicos padrão").
- **R-007.6 — Desfazer.** Uma parcela `PAID` pode voltar a `PENDING` ("Desfazer pagamento"):
  `paid_at` e `paid_amount` voltam a vazio. Valor e vencimento da parcela continuam os que eram
  (R-005.8 só recalcula na edição do contrato). Para corrigir data ou valor, desfaz-se e marca de
  novo (decisão 3).
- **R-007.7 — Coerência no banco.** `PAID` ⇔ `paid_at` e `paid_amount` preenchidos; nos outros
  status, ambos vazios (restrição `check`).
- **R-007.8 — Posse.** Parcela de outro locador responde 404.

### Exemplo

Parcela de R$ 1.920,00 com vencimento em 10/02/2027; contrato com multa de 10% e juros de 1% ao
mês. Pagamento em 25/02/2027 (15 dias de atraso):

| | Cálculo | Valor |
|---|---|---|
| Parcela | | R$ 1.920,00 |
| Multa | 1.920,00 × 10% | R$ 192,00 |
| Juros | 1.920,00 × 1% × 15/30 | R$ 9,60 |
| **Total sugerido** | | **R$ 2.121,60** |

Com pagamento em 10/02/2027 ou antes, o valor sugerido é R$ 1.920,00.

## Dados

Nenhuma coluna nova: `paid_at` e `paid_amount` já existem em `charges` (spec 005).

Migração `V6__charges_payment_check.sql`: restrição da R-007.7.

```sql
alter table charges add constraint ck_charges_payment check (
    (status = 'PAID' and paid_at is not null and paid_amount is not null)
    or (status <> 'PAID' and paid_at is null and paid_amount is null));
```

## API

| Método | Rota | Corpo / parâmetros | Respostas |
|---|---|---|---|
| `GET` | `/api/v1/charges/{id}/amount-due?date=AAAA-MM-DD` | `date` opcional, padrão hoje | 200 `{ date, daysLate, amount, lateFee, interest, total }`, 404, 409 |
| `POST` | `/api/v1/charges/{id}/payment` | `{ paidAt, paidAmount }` | 200 parcela atualizada, 400, 404, 409 |
| `DELETE` | `/api/v1/charges/{id}/payment` | | 200 parcela atualizada, 404, 409 |

A parcela devolvida tem o formato da lista (spec 005), que já inclui `paidAt` e `paidAmount`.

Erros:

| Código | HTTP | Mensagem |
|---|---|---|
| `CHARGE_NOT_FOUND` | 404 | Parcela não encontrada. |
| `CHARGE_NOT_PENDING` | 409 | Esta parcela não está em aberto. |
| `CHARGE_NOT_PAID` | 409 | Esta parcela não está paga. |
| validação | 400 | "Informe a data do pagamento." / "A data do pagamento não pode ser futura." / "Informe um valor maior que zero." |

## Telas

- **Parcelas do contrato:** parcelas a vencer e em atraso ganham o botão "Recebi", ao lado de "Pix".
- **Janela "Registrar pagamento"** (diálogo):
  - competência, vencimento e valor da parcela;
  - "Data do pagamento" (padrão hoje, sem datas futuras no seletor);
  - "Valor recebido", preenchido com o valor sugerido; ao trocar a data, a sugestão é refeita;
  - com atraso na data escolhida: "Pago com N dias de atraso: multa R$ X + juros R$ Y (percentuais
    do contrato)." e o link "Usar valor da parcela (R$ Z)";
  - botões "Cancelar" e "Confirmar pagamento"; ao confirmar, "Pagamento registrado." e a lista
    atualiza.
- **Parcela paga:** "Paga em 25/02/2027 — R$ 2.121,60". Se o valor recebido for menor que o da
  parcela, mostra também "R$ X a menos que o valor da parcela." Ação "Desfazer pagamento", com
  confirmação ("A parcela volta a ficar em aberto.").

## Critérios de aceite

Regras (testes unitários do cálculo):

- **CA-007.1** — Pagamento no dia do vencimento ou antes: multa e juros zero, total = valor da
  parcela.
- **CA-007.2** — Exemplo da seção de regras: R$ 1.920,00, 10% e 1% ao mês, 15 dias de atraso →
  multa R$ 192,00, juros R$ 9,60, total R$ 2.121,60.
- **CA-007.3** — Contrato sem multa e sem juros (vazios): total = valor da parcela, mesmo com
  atraso.
- **CA-007.4** — Arredondamento: R$ 1.000,00 com juros de 1% ao mês e 1 dia de atraso → juros
  R$ 0,33; com 2% e 1 dia → R$ 0,67.

Backend (integração):

- **CA-007.5** — Dada uma parcela pendente, quando o locador registra o pagamento com data e
  valor, então ela fica `PAID` com `paidAt` e `paidAmount`, e a lista do contrato mostra isso.
- **CA-007.6** — Parcela em atraso também pode ser paga; depois disso volta com `overdue = false`.
- **CA-007.7** — Data futura, valor zero ou negativo, ou campos ausentes respondem 400 com a
  mensagem da tabela.
- **CA-007.8** — Registrar pagamento de parcela paga ou cancelada responde 409
  `CHARGE_NOT_PENDING`.
- **CA-007.9** — Valor recebido diferente do sugerido (a mais ou a menos) é aceito e a parcela
  fica `PAID`.
- **CA-007.10** — Desfazer o pagamento volta a parcela a `PENDING`, sem `paidAt` e `paidAmount`,
  com o mesmo valor e vencimento; desfazer parcela não paga responde 409 `CHARGE_NOT_PAID`.
- **CA-007.11** — `amount-due` devolve dias de atraso, multa, juros e total para a data pedida,
  e para hoje sem a data.
- **CA-007.12** — Parcela de contrato encerrado que ainda está pendente pode ser paga.
- **CA-007.13** — O banco recusa `PAID` sem data ou valor, e `PENDING` com data ou valor
  (restrição da R-007.7).
- **CA-007.14** — Parcela de outro locador responde 404 nas três rotas; sem sessão, 401.

Telas:

- **CA-007.15** — Na lista de parcelas, "Recebi" abre a janela com a data de hoje e o valor da
  parcela; "Confirmar pagamento" mostra "Pagamento registrado." e a parcela aparece como
  "Paga em … — R$ …".
- **CA-007.16** — Em parcela em atraso, a janela mostra dias de atraso, multa e juros e sugere o
  total; "Usar valor da parcela" troca o valor pelo da parcela.
- **CA-007.17** — "Desfazer pagamento", confirmado, volta a parcela para "A vencer" ou "Em atraso".
- **CA-007.18** — Parcela paga com valor menor mostra a diferença; parcela paga e cancelada não
  têm "Recebi" nem "Pix".

Os testes usam o relógio fixo de teste (bean `Clock`), como na spec 005.

## Decisões em aberto

1. **Multa e juros na baixa.** Calcular e sugerir o valor com multa e juros quando o pagamento é
   em atraso (R-007.5), ou deixar sempre o valor da parcela e o locador soma por conta própria?
   **Recomendação:** calcular e sugerir, com o link para voltar ao valor da parcela. É o momento em
   que o locador precisa da conta, e os percentuais já estão no contrato.
2. **Valor recebido diferente.** Aceitar qualquer valor > 0 e marcar `PAID` (sem saldo devedor),
   ou tratar valor menor como pagamento parcial, deixando o saldo em aberto?
   **Recomendação:** aceitar e marcar `PAID`, mostrando a diferença quando for a menos. Pagamento
   parcial exige várias baixas por parcela, que é o papel da tabela `payments` do v1. Quem recebeu
   menos pode deixar a parcela em aberto até receber o resto.
3. **Corrigir uma baixa.** Só "Desfazer pagamento" (e marcar de novo) ou também editar data e
   valor de uma parcela paga? **Recomendação:** só desfazer; uma tela e uma rota a menos, e o
   resultado é o mesmo em dois cliques.
4. **Onde fica o botão.** Na lista de parcelas do contrato ("Recebi"), e também dentro da janela do
   Pix? **Recomendação:** só na lista por enquanto; o painel (spec 008) deve reaproveitar a mesma
   janela.
5. **Fim de semana e feriado.** Vencimento que cai em dia não útil: contar atraso a partir do dia
   útil seguinte? **Recomendação:** não tratar no v0; contar dias corridos a partir do vencimento.
   Exige calendário de feriados (nacionais e municipais) e o locador pode ajustar o valor na hora.
6. **Restrição no banco.** Criar o `check` da R-007.7 (migração V6)? **Recomendação:** sim; custa
   uma linha e impede parcela paga sem data ou valor, que estragaria painel e Carnê-Leão.

## Histórico

- 2026-12-09 — rascunho.
