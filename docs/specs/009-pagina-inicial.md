# Spec 009 — Página inicial (apresentação do produto)

- **Status:** Implementada; fora de uso desde a spec 013 (o código fica em `features/landing`, sem rota)
- **Item do escopo:** fora da lista numerada do `AGENTS.md`; necessária para o lançamento (hoje quem
  digita o endereço cai direto no login, sem saber o que é o zéAluguel)
- **Depende de:** identidade visual zéAluguel (logo, cores e fonte já no frontend); conta e login (já implementados)
- **Desenho aprovado:** direção A ("Direto ao produto") com a seção de perguntas da direção B, na tela
  de propostas https://claude.ai/artifact/EYNhfkj8651gWHBVWhzahD

## Objetivo

Quem chega em `zealuguel.com.br` sem estar logado entende em poucos segundos o que o produto faz,
quanto custa, e é convidado a criar a conta. Quem já tem conta continua caindo direto no painel.

## Fora do escopo

- **Renderização no servidor ou pré-renderização (SSR/SSG)** para buscadores: o Angular já roda no
  navegador e o Google lê páginas assim; título e descrição ficam no `index.html` (decisão 3).
- **Cobrança da assinatura**: fica para quando houver gateway de assinatura. O limite de imóveis está
  na spec 011.
- **Termos de uso e política de privacidade**: são pendência do lançamento público (`AGENTS.md`),
  com spec própria (012, que também acrescentou os links ao rodapé).
- **Depoimentos e números de clientes**: ainda não existem; entram quando houver locadores usando.
- **Blog, ferramentas grátis (calculadora de reajuste) e outras páginas de conteúdo**: pós-MVP.

## Regras de negócio

- **R-009.1 — Quem vê.** Em `/`, visitante sem sessão vê a página inicial; locador com sessão vê o
  painel (tela "Início", spec 008), no mesmo endereço (decisão 1). Em `/entrar` e `/criar-conta`
  nada muda.
- **R-009.2 — Convites.** Os botões "Criar conta grátis" levam a `/criar-conta`; "Entrar" leva a
  `/entrar`. Os links "Como funciona" e "Preço" do topo rolam a página até as seções.
- **R-009.3 — Só o que existe.** A página só apresenta como disponível o que o sistema já faz (v0).
  Recursos do v1 aparecem marcados "Em breve": lembretes por e-mail e cobrança no WhatsApp,
  reajuste automático, relatório do Carnê-Leão.
- **R-009.4 — Preço.** Substituída pela R-011.7 (spec 011): grátis para 1 imóvel; mais imóveis, "Em
  breve".
- **R-009.5 — Conteúdo estático.** A página não chama a API além da checagem de sessão que o
  Angular já faz; a prévia do painel no topo é uma ilustração com valores de exemplo, não dados reais.
- **R-009.6 — Celular.** A página funciona a partir de 360 px de largura: o menu e as colunas se
  reorganizam, sem rolagem lateral.

## Dados

Nenhuma tabela nova.

## API

Nenhuma rota nova.

## Telas

Página `/` para visitantes, nesta ordem (textos como no desenho aprovado):

1. **Topo:** logo (leva ao topo da página), "Como funciona", "Preço", "Entrar" e o botão
   "Criar conta grátis".
2. **Abertura:** "Para quem aluga sem imobiliária", o título "Seus aluguéis cobrados e conferidos,
   sem planilha.", o texto de apoio, o botão "Criar conta grátis" e "Grátis para 1 imóvel. Sem
   cartão.". Ao lado (abaixo, no celular), a prévia do painel: recebido no mês, em atraso e três
   parcelas de exemplo com as situações "8 dias de atraso", "Paga" e "Pix pronto".
3. **Como funciona** ("Em três passos, todo mês"): cadastre o contrato, envie o Pix, saiba quem pagou.
4. **Recursos** ("Tudo o que a planilha não faz"): multa e juros calculados, contrato sempre à mão,
   dados protegidos; e, marcados "Em breve", lembretes e WhatsApp, reajuste automático e relatório
   do Carnê-Leão.
5. **Preço** ("Preço simples"): os dois cartões de R-011.7.
6. **Perguntas frequentes:** preciso de CNPJ ou imobiliária?; o dinheiro do aluguel passa pelo
   zéAluguel?; quanto custa?; os dados dos meus inquilinos ficam seguros?
7. **Convite final:** "Sua primeira cobrança em menos de 5 minutos." e "Criar conta grátis".
8. **Rodapé:** "zéAluguel", "Termos de uso", "Política de privacidade" e o e-mail de contato
   (spec 012).

Título da aba: "zéAluguel · Gestão de aluguéis para o pequeno locador". O `index.html` ganha
`<meta name="description">` com a frase da abertura.

## Critérios de aceite

Frontend (unitário):

- **~~CA-009.1~~** — (removido pela spec 013: a página não tem mais rota) Sem sessão, `/` abre a página inicial; com sessão, `/` abre a tela "Início" do
  painel. Nenhum dos dois casos redireciona para `/entrar`.

Telas:

- **~~CA-009.2~~** — (removido pela spec 013: a página não tem mais rota) Visitante abre `/`, vê o título "Seus aluguéis cobrados e conferidos, sem
  planilha." e, em "Criar conta grátis", chega à tela de cadastro.
- **~~CA-009.3~~** — (removido pela spec 013: a página não tem mais rota) Visitante clica em "Entrar" na página inicial e chega à tela de login.
- **~~CA-009.4~~** — (removido pela spec 013: a página não tem mais rota) Locador logado que abre `/` vê o painel ("Olá, …"), e não a página inicial; ao
  sair, volta para a página inicial.
- **~~CA-009.5~~** — (removido pela spec 013: a página não tem mais rota) A página mostra os recursos do v1 marcados "Em breve". (O preço passou para o
  CA-011.12.)
- **~~CA-009.6~~** — (removido pela spec 013: a página não tem mais rota) Em 360 px de largura, a página não tem rolagem lateral e o botão "Criar conta
  grátis" da abertura fica visível sem rolar.

## Decisões

Respondidas em 2026-12-13 (todas as recomendações aprovadas):

1. Visitante e locador logado usam o mesmo `/`; o Angular escolhe a tela pela sessão → R-009.1.
2. Sem links de termos de uso e privacidade no rodapé até os textos existirem → Fora do escopo,
   Telas.
3. Só título e descrição no `index.html`; sem pré-renderização por enquanto → Fora do escopo, Telas.

## Histórico

- 2026-12-13 — rascunho. Desenho escolhido: direção A com as perguntas da B; preço adicional
  R$ 29,90 (antes, exemplo de R$ 9,90 no `AGENTS.md`).
- 2026-12-13 — decisões respondidas; spec aprovada.
- 2026-12-13 — implementada; `scripts/validate-spec.sh 009` passa (6 critérios). Componente
  `features/landing`, rota `/` com `visitorGuard` (com sessão a rota é ignorada, sem redirecionar,
  e `/` cai no painel). Ao sair, o shell navega para `/` com `onSameUrlNavigation: 'reload'`, senão
  saindo do próprio "Início" o Angular não reavalia as rotas. `withInMemoryScrolling` liga os links
  para as seções e volta ao topo a cada navegação. A página usa as cores da marca, não o tema do
  Material, e redefine a altura de linha herdada do tema (20 px fixos).
- 2026-12-16 — preço e textos relacionados alterados pela spec 011.
- 2026-12-16 — rodapé com os textos legais (spec 012).
- 2026-12-21 — página sem rota e critérios removidos pela spec 013 (uso privado).
