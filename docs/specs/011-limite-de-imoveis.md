# Spec 011 — Limite de 1 imóvel e preço do lançamento

- **Status:** Implementada
- **Item do escopo:** fora da lista numerada do `AGENTS.md`; aplica a decisão de preço de 2026-12-15,
  necessária para o lançamento
- **Depende de:** imóveis (já implementado), 004 (contratos), 009 (página inicial)
- **Altera:** 009 — preço (R-009.4, CA-009.5 e textos)

## Objetivo

No lançamento, o zéAluguel é grátis e cada locador administra 1 imóvel. Hoje o sistema aceita
quantos imóveis o locador quiser, e a página inicial promete 2 grátis e um preço por adicional que
ainda não dá para cobrar. Esta spec faz o sistema e a página dizerem a mesma coisa.

## Fora do escopo

- **Cobrança, planos e imóveis adicionais pagos**: spec própria, quando houver gateway de assinatura.
- **Limite diferente por locador**: só fará sentido com planos; até lá, o limite é igual para todos.
- **Lista de espera para quem tem mais imóveis**: ver decisão 3.
- **Limite de inquilinos e contratos**: não há. O de contratos já é consequência, porque cada imóvel
  tem no máximo um contrato ativo.

## Regras de negócio

- **R-011.1 — Limite.** Cada locador tem no máximo 1 imóvel **ativo**. Arquivados não contam
  (decisão 1).
- **R-011.2 — Onde vale.** Ao cadastrar e ao reativar um imóvel. Editar, arquivar e consultar nunca
  são bloqueados. Reativar um imóvel que já está ativo continua sem efeito e sem erro.
- **R-011.3 — Troca de imóvel.** Para cadastrar outro, o locador arquiva o atual. Vale a regra que já
  existe: com contrato ativo, é preciso encerrá-lo antes (R-004.12). O histórico do arquivado continua
  disponível.
- **R-011.4 — Quem já passou do limite.** Nada é arquivado nem bloqueado: o locador continua usando os
  imóveis que tem, e só não cadastra nem reativa outros enquanto estiver no limite ou acima dele
  (decisão 4).
- **R-011.5 — Pedidos simultâneos.** Dois cadastros ao mesmo tempo não furam o limite: a contagem e a
  gravação acontecem com a linha do locador bloqueada (`select … for update` em `owners`).
- **R-011.6 — Configuração.** O limite vem de `PROPERTY_LIMIT`, com padrão 1 (decisão 2). Valor
  menor que 1 impede o backend de subir.
- **R-011.7 — Preço na página inicial.** Substitui a R-009.4: grátis para 1 imóvel, com todos os
  recursos disponíveis e sem cartão. Para mais imóveis, "Em breve", sem valor (decisão 3).

## Dados

Nenhuma tabela ou migração nova.

| Variável | Uso | Padrão |
|---|---|---|
| `PROPERTY_LIMIT` | imóveis ativos por locador | `1` |

Os testes de outras specs que cadastram mais de um imóvel para o mesmo locador usam um limite maior
pela configuração de teste; os desta spec usam o padrão.

## API

Nenhuma rota nova.

| Método | Rota | O que muda |
|---|---|---|
| `POST` | `/api/v1/properties` | pode responder 409 `PROPERTY_LIMIT_REACHED` |
| `POST` | `/api/v1/properties/{id}/unarchive` | idem |
| `GET` | `/api/v1/auth/me` (e as demais que devolvem o locador) | ganha `propertyLimit`, para a tela não repetir o número |

| Código | HTTP | Mensagem |
|---|---|---|
| `PROPERTY_LIMIT_REACHED` | 409 | Por enquanto, cada conta pode ter 1 imóvel ativo. Para usar outro, arquive o atual. |

Com `PROPERTY_LIMIT` maior que 1, a mensagem e os avisos das telas trazem o número configurado, no plural.

Imóvel de outro locador continua respondendo 404 ao reativar, mesmo com o limite atingido.

## Telas

- **Imóveis:** no limite, o botão "Cadastrar imóvel" do topo dá lugar ao aviso "Por enquanto, cada
  conta pode ter 1 imóvel ativo. Para cadastrar outro, arquive o atual." O aviso aparece também em
  "Arquivados", onde "Reativar" continua visível e mostra a mensagem da API se for clicado.
- **Cadastrar imóvel** (`/imoveis/novo`), aberto pelo endereço com o limite atingido: mostra o aviso e
  o link "Voltar para imóveis", sem o formulário, para ninguém preencher tudo à toa.
- **Início:** "Próximo passo: cadastre seu imóvel" e "Sua chave Pix está cadastrada. Agora cadastre o
  imóvel que você aluga.", no singular.
- **Página inicial** (spec 009):

  | Onde | Hoje | Passa a ser |
  |---|---|---|
  | Acima do título | Para quem aluga de 1 a 10 imóveis | Para quem aluga sem imobiliária |
  | Ao lado do botão | Grátis até 2 imóveis. Sem cartão. | Grátis para 1 imóvel. Sem cartão. |
  | Cartão 1 do preço | Até 2 imóveis · Grátis · Todos os recursos, sem prazo e sem cartão. | 1 imóvel · Grátis · Todos os recursos disponíveis, sem cartão. |
  | Cartão 2 do preço | A partir do 3º imóvel · R$ 29,90 · Por imóvel adicional, por mês. | Mais imóveis · Em breve · Estamos preparando um plano para quem tem mais de um. |
  | Pergunta "Quanto custa?" | Grátis até 2 imóveis. A partir do terceiro, R$ 29,90 por imóvel por mês. | Nada. Por enquanto, cada conta administra 1 imóvel, de graça. O plano para mais imóveis vem depois. |
  | Descrição no `index.html` | … Grátis até 2 imóveis. | … Grátis para 1 imóvel. |

  A prévia do painel passa a mostrar três parcelas do mesmo imóvel, "Apto Centro", em meses
  diferentes, para não ilustrar o que a conta ainda não permite (R-009.3).

## Critérios de aceite

Backend:

- **CA-011.1** — Dado um locador sem imóvel ativo, quando cadastra um, então responde 201; quando
  cadastra o segundo, então responde 409 `PROPERTY_LIMIT_REACHED` e nada é gravado.
- **CA-011.2** — Dado um locador no limite, quando arquiva o imóvel e cadastra outro, então responde
  201; quando tenta reativar o primeiro, então responde 409 e ele continua arquivado.
- **CA-011.3** — Dado um locador no limite, quando edita o imóvel ou chama reativar no que já está
  ativo, então responde 200.
- **CA-011.4** — Dado um locador com mais imóveis ativos que o limite, então todos continuam na lista
  e editáveis, e um novo cadastro responde 409.
- **CA-011.5** — Dado um locador sem imóvel, quando dois cadastros chegam ao mesmo tempo, então um
  responde 201 e o outro, 409.
- **CA-011.6** — Dado um locador no limite, então outro locador cadastra o seu normalmente; e reativar
  imóvel alheio responde 404.
- **CA-011.7** — Dado `PROPERTY_LIMIT` igual a 2, então o segundo cadastro responde 201, o terceiro
  responde 409, e `GET /auth/me` devolve `propertyLimit` 2; sem a variável, devolve 1.
- **CA-011.8** — Dado `PROPERTY_LIMIT` igual a 0, então a configuração é recusada ao iniciar.

Telas:

- **CA-011.9** — O locador cadastra o imóvel e, em "Imóveis", vê o aviso no lugar do botão
  "Cadastrar imóvel"; depois de arquivá-lo, o botão volta.
- **CA-011.10** — No limite, `/imoveis/novo` mostra o aviso e o link de volta, sem o formulário.
- **CA-011.11** — No limite, "Reativar" em um arquivado mostra a mensagem da API e ele continua na
  lista de arquivados.
- **~~CA-011.12~~** — (removido pela spec 013: a página inicial não tem mais rota) A página inicial mostra "Grátis" para 1 imóvel e "Em breve" para mais imóveis, e não
  contém "2 imóveis" nem "R$ 29,90".

Na spec 009, no mesmo PR: a R-009.4 aponta para a R-011.7, e o CA-009.5 fica só com os recursos
"Em breve" (o preço passa para o CA-011.12).

## Decisões

Respondidas em 2026-12-16 (todas as recomendações aprovadas):

1. Só imóveis ativos contam para o limite; contar os arquivados prenderia quem vendeu o imóvel ou
   errou o cadastro → R-011.1.
2. Limite configurável em `PROPERTY_LIMIT`, com padrão 1 → R-011.6.
3. Para quem tem mais de um imóvel, "Em breve", sem preço e sem coletar e-mails → R-011.7.
4. Contas que já passaram do limite ficam como estão; só não cadastram nem reativam outros →
   R-011.4.

## Tarefas

- [x] **T-011.1** — Limite no backend: `PROPERTY_LIMIT` validada ao iniciar (`application.yml`,
  `.env.sample`, `AGENTS.md`), contagem com a linha do locador bloqueada e 409 ao cadastrar e ao
  reativar. Na mesma tarefa, limite maior em `src/test/resources/application.properties`, para os
  testes das outras specs continuarem verdes. Critérios: CA-011.1, CA-011.2, CA-011.3, CA-011.4,
  CA-011.5, CA-011.6, CA-011.8.
- [x] **T-011.2** — `propertyLimit` em todas as respostas que devolvem o locador (cadastro, login,
  `GET /auth/me` e `PUT /owners/me`) e no modelo do frontend. Critérios: CA-011.7.
- [x] **T-011.3** — Telas do locador: aviso em "Imóveis" e em `/imoveis/novo`, erro ao reativar e
  textos do "Início" no singular. Critérios: CA-011.9, CA-011.10, CA-011.11.
- [x] **T-011.4** — Página inicial: textos de preço, frase acima do título, prévia com um só imóvel e
  descrição no `index.html`; ajuste da R-009.4 e do CA-009.5 na spec 009 e no teste dele, e do item
  "Preço" no `AGENTS.md`. Critérios: CA-011.12.
- [x] **T-011.5** — Fechamento: conferir as telas em 360 px de largura e rodar o validador. Pronta
  quando `scripts/validate-spec.sh 011` e `scripts/validate-spec.sh 009` passam, com as telas.

## Histórico

- 2026-12-16 — rascunho.
- 2026-12-16 — decisões respondidas; spec aprovada e dividida em 5 tarefas.
- 2026-12-16 — implementada; `scripts/validate-spec.sh 011` (12 critérios) e `009` (6) passam. O limite
  fica em `owner/OwnerLimits`, e a conferência, em `PropertyService`. Os testes de tela da 011 precisam
  do backend com `PROPERTY_LIMIT` no padrão.
- 2026-12-21 — spec 013: produção e homologação usam `PROPERTY_LIMIT` 10; o padrão continua 1. A R-011.7 (preço) deixa de valer.
