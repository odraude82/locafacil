# Spec 009 — Página inicial (apresentação do produto)

- **Status:** Rascunho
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
- **Cobrança da assinatura e limite de 2 imóveis grátis**: a página mostra o preço, mas o sistema
  ainda não cobra nem limita. Fica para quando houver gateway de assinatura.
- **Termos de uso e política de privacidade**: são pendência do lançamento público (`AGENTS.md`),
  com spec própria. Enquanto não existirem, o rodapé não tem esses links (decisão 2).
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
- **R-009.4 — Preço.** Grátis até 2 imóveis, com todos os recursos, sem prazo e sem cartão. A partir
  do terceiro, R$ 29,90 por imóvel adicional por mês.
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
2. **Abertura:** "Para quem aluga de 1 a 10 imóveis", o título "Seus aluguéis cobrados e conferidos,
   sem planilha.", o texto de apoio, o botão "Criar conta grátis" e "Grátis até 2 imóveis. Sem
   cartão.". Ao lado (abaixo, no celular), a prévia do painel: recebido no mês, em atraso e três
   parcelas de exemplo com as situações "8 dias de atraso", "Paga" e "Pix pronto".
3. **Como funciona** ("Em três passos, todo mês"): cadastre o contrato, envie o Pix, saiba quem pagou.
4. **Recursos** ("Tudo o que a planilha não faz"): multa e juros calculados, contrato sempre à mão,
   dados protegidos; e, marcados "Em breve", lembretes e WhatsApp, reajuste automático e relatório
   do Carnê-Leão.
5. **Preço** ("Preço simples"): os dois cartões de R-009.4.
6. **Perguntas frequentes:** preciso de CNPJ ou imobiliária?; o dinheiro do aluguel passa pelo
   zéAluguel?; quanto custa?; os dados dos meus inquilinos ficam seguros?
7. **Convite final:** "Sua primeira cobrança em menos de 5 minutos." e "Criar conta grátis".
8. **Rodapé:** "zéAluguel · zealuguel.com.br".

Título da aba: "zéAluguel · Gestão de aluguéis para o pequeno locador". O `index.html` ganha
`<meta name="description">` com a frase da abertura.

## Critérios de aceite

Frontend (unitário):

- **CA-009.1** — Sem sessão, `/` abre a página inicial; com sessão, `/` abre a tela "Início" do
  painel. Nenhum dos dois casos redireciona para `/entrar`.

Telas:

- **CA-009.2** — Visitante abre `/`, vê o título "Seus aluguéis cobrados e conferidos, sem
  planilha." e, em "Criar conta grátis", chega à tela de cadastro.
- **CA-009.3** — Visitante clica em "Entrar" na página inicial e chega à tela de login.
- **CA-009.4** — Locador logado que abre `/` vê o painel ("Olá, …"), e não a página inicial; ao
  sair, volta para a página inicial.
- **CA-009.5** — A página mostra os dois preços (Grátis até 2 imóveis; R$ 29,90 por imóvel
  adicional) e os recursos do v1 marcados "Em breve".
- **CA-009.6** — Em 360 px de largura, a página não tem rolagem lateral e o botão "Criar conta
  grátis" da abertura fica visível sem rolar.

## Decisões em aberto

1. **Endereço da página para quem já tem conta.** Visitante e locador logado usam o mesmo `/`, e o
   Angular decide o que mostrar pela sessão; ou a página inicial fica em `/` e o painel muda para
   `/painel`. **Recomendação:** o mesmo `/`. Ninguém precisa reaprender o endereço, os links já
   existentes continuam valendo, e quem tem conta nunca vê a propaganda.
2. **Termos de uso e privacidade no rodapé.** Pôr os links agora, apontando para páginas "em
   construção", ou deixá-los fora até os textos existirem. **Recomendação:** deixar fora. Link para
   página vazia passa impressão ruim; os textos entram com a spec própria antes do lançamento
   público.
3. **Buscadores.** Só título e descrição no `index.html` agora, ou já pré-renderizar a página
   inicial (Angular SSG) para o Google ler sem executar JavaScript. **Recomendação:** só título e
   descrição agora. O Google lê páginas Angular; a pré-renderização acrescenta configuração no build
   e pode entrar quando houver trabalho de divulgação.

## Histórico

- 2026-12-13 — rascunho. Desenho escolhido: direção A com as perguntas da B; preço adicional
  R$ 29,90 (antes, exemplo de R$ 9,90 no `AGENTS.md`).
