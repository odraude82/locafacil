# Spec 008 — Painel (recebido no mês, em atraso, próximos vencimentos)

- **Status:** Rascunho
- **Item do escopo:** v0, item 8 do `AGENTS.md`
- **Depende de:** 005 — parcelas; 006 — Pix; 007 — baixa manual
- **É base para:** v1 — lembretes, botão "cobrar no WhatsApp", card da reforma tributária

## Objetivo

Ao entrar, o locador vê numa tela só o que importa no dia: quanto já recebeu no mês, quem está
devendo e o que vence em seguida. Hoje ele precisa abrir as parcelas de cada contrato. Com o
painel, ele resolve a maior parte do trabalho na tela inicial: registra o pagamento ("Recebi") e
manda o Pix.

## Fora do escopo

- **Navegar entre meses e ver histórico** (recebido em meses anteriores, gráfico do ano): ver
  decisão 6. O relatório mensal fica para o v1 (Carnê-Leão).
- **Botão "cobrar no WhatsApp"**: v1, item 10. O painel já deixa o espaço para ele nas parcelas
  em atraso.
- **Lembretes por e-mail**: v1, item 9.
- **Card da reforma tributária**: v1, item 14.
- **Filtro por imóvel ou inquilino**: com 1 a 10 imóveis, as listas são curtas.
- **Despesas, saldo e lucro**: o produto não controla despesas.

## Regras de negócio

- **R-008.1 — Onde aparece.** O painel fica na tela inicial ("Início") e aparece quando o locador
  tem pelo menos um contrato. Enquanto o onboarding não terminar, o aviso do próximo passo continua
  acima do painel (decisão 1).
- **R-008.2 — "Hoje" e "mês atual".** Data em America/Sao_Paulo (bean `Clock`). O mês atual vai do
  dia 1 ao último dia do mês de hoje.
- **R-008.3 — Recebido no mês.** Soma de `paid_amount` das parcelas `PAID` com `paid_at` no mês
  atual, de qualquer competência e de qualquer contrato, inclusive encerrado (regime de caixa, o
  mesmo do Carnê-Leão; decisão 2). Mostra também quantas parcelas entraram na soma.
- **R-008.4 — Em atraso.** Parcelas `PENDING` com `due_date` antes de hoje (R-005.11), de qualquer
  contrato, inclusive encerrado. Mostra o total (soma de `amount`), a quantidade e a lista, da mais
  antiga para a mais recente (`due_date`, depois `id`). Cada item mostra os dias de atraso (dias
  corridos entre o vencimento e hoje). O total não inclui multa e juros (decisão 3).
- **R-008.5 — Próximos vencimentos.** Parcelas `PENDING` com `due_date` de hoje até hoje + 29 dias
  (30 dias, contando hoje), em ordem de vencimento (decisão 4). Parcela que vence hoje está aqui, não
  em atraso.
- **R-008.6 — Parcelas canceladas** não aparecem em nenhum bloco.
- **R-008.7 — Identificação.** Cada parcela das listas mostra o imóvel (apelido, ou endereço quando
  não há apelido), o inquilino, a competência, o vencimento e o valor, e leva às parcelas do contrato.
- **R-008.8 — Ações.** Parcelas em atraso e próximas têm "Recebi" (janela da spec 007) e "Pix"
  (janela da spec 006). Ao registrar o pagamento, o painel é recarregado (decisão 5).
- **R-008.9 — Posse.** O painel só soma e lista parcelas do locador autenticado (`owner_id`).

### Exemplo

Hoje = 15/03/2027. Três contratos:

| Imóvel | Inquilino | Parcela (vencimento) | Valor | Situação |
|---|---|---|---|---|
| Apto Centro | Ana | 10/02/2027 | R$ 1.920,00 | paga em 25/02/2027, R$ 2.121,60 |
| Apto Centro | Ana | 10/03/2027 | R$ 1.920,00 | paga em 12/03/2027, R$ 1.920,00 |
| Apto Centro | Ana | 10/04/2027 | R$ 1.920,00 | pendente |
| Casa Jardim | Bruno | 05/02/2027 | R$ 1.200,00 | paga em 08/03/2027, R$ 1.250,00 |
| Casa Jardim | Bruno | 05/03/2027 | R$ 1.200,00 | pendente |
| Casa Jardim | Bruno | 05/04/2027 | R$ 1.200,00 | pendente |
| Sala 302 | Carla | 20/03/2027 | R$ 800,00 | pendente |
| Sala 302 | Carla | 20/04/2027 | R$ 800,00 | pendente |

O painel mostra:

- **Recebido em março:** R$ 3.170,00 (2 pagamentos): Ana em 12/03 e Bruno em 08/03 (parcela de
  fevereiro paga com atraso). O pagamento de 25/02 é de fevereiro e não entra.
- **Em atraso:** R$ 1.200,00 (1 parcela): Casa Jardim, Bruno, vencida em 05/03/2027, 10 dias.
- **Próximos 30 dias (15/03 a 13/04):** Sala 302, 20/03, R$ 800,00; Casa Jardim, 05/04,
  R$ 1.200,00; Apto Centro, 10/04, R$ 1.920,00. A parcela da Sala 302 de 20/04 fica de fora.

## Dados

Nenhuma tabela nova. As consultas usam o índice `(owner_id, due_date)` de `charges` (spec 005).
Para o "recebido no mês", avaliar na implementação se vale um índice em `(owner_id, paid_at)`; com
o volume esperado (até 10 contratos, 12 parcelas à frente cada), provavelmente não.

## API

| Método | Rota | Corpo / parâmetros | Respostas |
|---|---|---|---|
| `GET` | `/api/v1/dashboard` | | 200 painel, 401 |

Uma rota só, que devolve os três blocos de uma vez (decisão 7):

```json
{
  "today": "2027-03-15",
  "received": { "month": "2027-03-01", "total": 3170.00, "count": 2 },
  "overdue": { "total": 1200.00, "count": 1, "charges": [ ... ] },
  "upcoming": { "from": "2027-03-15", "to": "2027-04-13", "charges": [ ... ] }
}
```

Cada parcela das listas tem os campos da lista de parcelas do contrato (spec 005/007: `id`,
`referenceMonth`, `dueDate`, `amount`, `status`, `overdue`, …) e mais `leaseId`, `propertyLabel`
(apelido ou endereço), `tenantName` e, nas em atraso, `daysLate`.

## Telas

Tela inicial (`/`), abaixo da saudação e do aviso de onboarding, quando houver:

- **Três cartões de resumo** lado a lado no computador, empilhados no celular:
  - "Recebido em março" — R$ 3.170,00 — "2 pagamentos";
  - "Em atraso" — R$ 1.200,00 — "1 parcela" (destacado quando há atraso);
  - "Próximos 30 dias" — R$ 3.920,00 — "3 parcelas".
- **Lista "Em atraso"**: cartões como os da lista de parcelas, com imóvel e inquilino no título,
  vencimento, valor, "10 dias de atraso" e os botões "Recebi" e "Pix". Sem atraso: "Nenhuma parcela
  em atraso."
- **Lista "Próximos vencimentos"**: mesmo formato, sem os dias de atraso. Vazia: "Nenhuma parcela
  vence nos próximos 30 dias."
- O título de cada cartão de parcela leva a `/contratos/:id/parcelas`.
- Sem nenhum contrato: o painel não aparece; só o aviso de onboarding (R-008.1).

## Critérios de aceite

Backend (integração, com o exemplo da seção de regras e relógio fixo em 15/03/2027):

- **CA-008.1** — Recebido no mês soma `paid_amount` das parcelas pagas no mês atual, de qualquer
  competência: R$ 3.170,00 e 2 pagamentos; o pagamento de fevereiro não entra.
- **CA-008.2** — Em atraso lista só as `PENDING` vencidas antes de hoje, da mais antiga para a mais
  recente, com total, quantidade e dias de atraso (Casa Jardim, 05/03, 10 dias).
- **CA-008.3** — Próximos vencimentos lista as `PENDING` com vencimento de hoje até hoje + 29 dias,
  em ordem de vencimento; parcela que vence hoje está aqui, não em atraso; a de 20/04 fica de fora.
- **CA-008.4** — Parcelas canceladas não aparecem em nenhum bloco; parcela pendente de contrato
  encerrado aparece em atraso ou nos próximos vencimentos.
- **CA-008.5** — Cada parcela traz `leaseId`, `propertyLabel` (endereço quando o imóvel não tem
  apelido) e `tenantName`.
- **CA-008.6** — Locador sem contratos recebe o painel zerado e com listas vazias.
- **CA-008.7** — Parcelas e pagamentos de outro locador não entram em nenhum total nem lista; sem
  sessão, 401.

Telas:

- **CA-008.8** — Com contrato e parcela em atraso, a tela inicial mostra os três cartões de resumo e
  a parcela em "Em atraso", com os dias de atraso e destaque.
- **CA-008.9** — "Recebi" numa parcela em atraso do painel abre a janela de pagamento; ao confirmar,
  a parcela sai de "Em atraso" e o "Recebido em …" aumenta.
- **CA-008.10** — Sem atraso e sem vencimentos próximos, as listas mostram as mensagens de vazio;
  sem contrato, o painel não aparece.
- **CA-008.11** — O título do cartão de parcela leva às parcelas do contrato.

## Decisões em aberto

1. **Onde fica o painel?** Na tela inicial, abaixo do aviso de onboarding, assim que existir um
   contrato; ou numa rota própria (`/painel`) no menu. **Recomendação:** na tela inicial. É a
   primeira coisa que o locador vê, e o aviso de onboarding já some quando ele termina os passos.
2. **"Recebido no mês" por data de pagamento ou por vencimento?** Por data de pagamento (`paid_at`
   no mês, regime de caixa), ou "parcelas que vencem no mês e já foram pagas". **Recomendação:** por
   data de pagamento. É o que caiu na conta no mês e o que vai para o Carnê-Leão. A parcela de
   fevereiro paga em março conta em março.
3. **Total em atraso com multa e juros?** Somar só o valor das parcelas, ou o valor com multa e juros
   até hoje. **Recomendação:** só o valor das parcelas. A multa e os juros aparecem na janela
   "Recebi" (spec 007), que é onde o locador decide quanto cobrar. Assim o painel não precisa
   calcular cada parcela.
4. **Janela dos "próximos vencimentos".** Próximos 30 dias, até o fim do mês atual, ou próximos
   7 dias. **Recomendação:** 30 dias. Não fica vazia no fim do mês (como ficaria "até o fim do mês")
   e mostra, em geral, uma parcela por contrato.
5. **Ações no painel.** "Recebi" e "Pix" nas parcelas, ou só a lista com link para as parcelas do
   contrato. **Recomendação:** "Recebi" e "Pix", reaproveitando as janelas das specs 006 e 007 (a
   decisão 4 da spec 007 já previa isso). É o atalho que mais poupa cliques.
6. **Mostrar "previsto no mês" e navegar entre meses?** Além do recebido, mostrar "R$ X de R$ Y
   previstos" e setas para meses anteriores. **Recomendação:** não, por enquanto. Misturar caixa
   (recebido) e competência (previsto) confunde, e o histórico mensal é o relatório do Carnê-Leão
   (v1).
7. **Uma rota de painel ou uma rota geral de parcelas com filtros?** A spec 005 previa
   `/api/v1/charges` com filtros por período e situação. **Recomendação:** uma rota só,
   `/api/v1/dashboard`, com os três blocos. A tela faz uma chamada, e os totais saem do banco. A rota
   geral com filtros entra quando alguma tela precisar dela (relatório do v1, por exemplo).

## Histórico

- 2026-12-10 — rascunho.
