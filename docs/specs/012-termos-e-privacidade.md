# Spec 012 — Termos de uso e política de privacidade

- **Status:** Implementada
- **Item do escopo:** fora da lista numerada; exigida pelo `AGENTS.md` ("Segurança e LGPD") antes do
  lançamento público
- **Depende de:** conta e cadastro (já implementados), 009 (página inicial), 010 (e-mail)
- **Altera:** 009 — rodapé da página inicial

> Esta spec organiza o que a lei pede e o que o sistema faz; não é consultoria jurídica. Os textos
> finais precisam da revisão da decisão 6.

## Objetivo

Antes de criar a conta, o locador sabe quem opera o zéAluguel (na fase inicial, só o nome do serviço e
o contato: R-012.11), quais são as regras e o que é feito com os dados dele e dos inquilinos. O
sistema guarda a prova do aceite e passa a se comportar como a política descreve.

## Fora do escopo

- **Excluir a conta e exportar os dados pela tela**: atendidos por e-mail no lançamento (decisão 3).
- **Aviso de cookies**: só há dois, o de sessão e o de segurança (`XSRF-TOKEN`), ambos necessários.
  Entra se um dia houver medição de audiência ou anúncios.
- **Novo aceite quando os textos mudarem**: a primeira mudança relevante terá spec própria. Esta já
  grava a versão aceita, que é o que permite fazer isso depois.
- **Contrato de locação e aviso de privacidade que o locador entrega ao inquilino**.
- **Registro de acessos (IP, data e hora) por 6 meses**: o art. 15 do Marco Civil o exige de empresas;
  com o CNPJ da decisão 1, passa a valer e terá spec própria, antes do lançamento.

## O que o sistema trata hoje

Levantado no código em 2026-12-16; é a base da política.

| Dado | De quem | Para quê | Observação |
|---|---|---|---|
| Nome, e-mail | locador | conta, login, e-mails de senha | |
| Senha | locador | login | só o hash |
| Chave Pix | locador | gerar o Pix das parcelas | pode ser CPF, e-mail ou celular; **sem** criptografia própria |
| Endereço e custos do imóvel | locador | contratos e parcelas | |
| Nome, CPF, e-mail, telefone | inquilino | contrato e cobrança | só o nome é obrigatório; CPF criptografado |
| Contrato, parcelas, pagamentos | ambos | cobrar e saber quem pagou | |
| PDF do contrato | ambos e terceiros (ex.: fiador) | guardar o documento | pode ter RG, estado civil etc.; **sem** criptografia própria |
| IP | visitante | limitar abuso | só em memória, por até 1 hora |

| Quem recebe | Para quê | Onde |
|---|---|---|
| Fly.io | hospedagem do sistema | EUA (Virgínia) |
| Neon | banco de dados, inclusive os PDFs | EUA (Virgínia) |
| Resend | envio dos e-mails de senha | EUA |
| Google Fonts | fontes da página | recebe o IP de **todo visitante**, sem necessidade → R-012.8 |

## Regras de negócio

### Textos

- **R-012.1 — Páginas.** `/termos` e `/privacidade` são públicas, abrem com ou sem sessão e mostram a
  data da versão. Linguagem simples, em pt-BR.
- **R-012.2 — Termos.** Cobrem, no mínimo: quem opera, na forma da R-012.11, e contato; o que o
  serviço faz e não faz (não é imobiliária, não recebe nem repassa o aluguel, não dá consultoria jurídica ou tributária); conta e
  senha; grátis para 1 imóvel, e que preço futuro não é cobrado sem novo aceite; responsabilidade do
  locador pelos dados que cadastra e por conferir valores e chave Pix; uso proibido; suspensão e
  encerramento; disponibilidade e responsabilidade, sem afastar direitos do Código de Defesa do
  Consumidor; mudanças nos termos; lei brasileira.
- **R-012.3 — Política.** Traz o que pedem o art. 9º da LGPD e o art. 17, § 2º, da Resolução CD/ANPD
  nº 19/2024: controlador, na forma da R-012.11, e contatos; dados, finalidades e bases legais;
  prazo de guarda; com quem são compartilhados e para quê; segurança; cookies; direitos do titular, como exercê-los e como reclamar
  à ANPD. A **transferência para os EUA** tem seção própria, com destaque: forma, duração, finalidade,
  país e responsabilidades.
- **R-012.4 — Papéis.** Para os dados do locador, o zéAluguel é controlador. Para os do inquilino, o
  locador decide o que cadastrar e o zéAluguel opera em nome dele (operador). Os termos dizem isso, e o
  locador se compromete a ter motivo legítimo para usar esses dados e a informar o inquilino. Pedido de
  inquilino que chegar ao zéAluguel é encaminhado ao locador.
- **R-012.5 — Só a verdade.** Os textos não prometem o que o sistema não faz. Em especial, dizem que
  o CPF é criptografado, sem estender isso à chave Pix e ao PDF.
- **R-012.11 — Dados do responsável.** Os dados de quem opera ficam em um único arquivo do frontend,
  usado pelas duas páginas. Até o CNPJ existir, as páginas identificam o serviço só pelo nome
  zéAluguel e pelo e-mail de contato, sem nome, CPF/CNPJ ou endereço (decisão 7).

### Aceite

- **R-012.6 — No cadastro.** Acima do botão "Criar conta": "Ao criar a conta, você concorda com os
  Termos de uso e declara que leu a Política de privacidade.", com links que abrem em outra aba, para
  não perder o que foi digitado (decisão 4).
- **R-012.7 — Prova.** Ao criar a conta, o servidor grava a versão vigente dos termos e o momento do
  aceite. A versão é uma data (ex.: `2027-01-15`), definida no backend e igual à exibida nas páginas.
  Contas que já existem ficam sem aceite e continuam funcionando (são de teste).

### Comportamento

- **R-012.8 — Sem terceiros na página.** A fonte Plus Jakarta Sans passa a ser servida pelo próprio
  sistema. A Material Symbols, hoje carregada do Google e não usada, é removida. O navegador não faz
  chamada a outro domínio.
- **R-012.9 — Pedidos dos titulares.** Canal por e-mail (decisão 2), com resposta em até 15 dias.
  Antes de atender, confirmar que quem pede é o dono da conta: o pedido deve vir do e-mail cadastrado.
- **R-012.10 — Exclusão.** Excluir uma conta apaga o locador e tudo o que é dele: imóveis,
  inquilinos, contratos, parcelas, PDFs e links de senha. As sessões, que ficam na memória, são encerradas reiniciando o sistema. Cópias de segurança
  do provedor somem no prazo dele, informado na política.

## Dados

Migração `V9__add_terms_acceptance_to_owners.sql`:

| Coluna em `owners` | Tipo | Observação |
|---|---|---|
| `terms_version` | `varchar(10)` | nula nas contas anteriores |
| `terms_accepted_at` | `timestamptz` | nula ou preenchida junto com a versão (`check`) |

`docs/operacao/pedidos-de-titulares.md`, com o passo a passo, e `scripts/delete-owner.sql`, que apaga
uma conta em uma única transação e mostra as contagens antes de confirmar.

Dependência nova no frontend: `@fontsource-variable/plus-jakarta-sans` (só os arquivos da fonte).

## API

Nenhuma rota nova. `POST /api/v1/auth/signup` não muda o corpo nem as respostas: o aceite é parte do
ato de criar a conta, e o servidor grava a versão vigente.

## Telas

- **`/termos` e `/privacidade`:** logo com link para `/`, título, "Versão de 15 de janeiro de 2027",
  índice com links para as seções e o texto. No celular (360 px), sem rolagem lateral.
- **Criar conta:** a frase da R-012.6.
- **Página inicial:** o rodapé ganha "Termos de uso", "Política de privacidade" e o e-mail de contato.
- **Área do locador:** rodapé com os mesmos links.

## Critérios de aceite

Backend:

- **CA-012.1** — Dado um cadastro novo, então a conta é gravada com a versão vigente dos termos e o
  momento do aceite (relógio fixo no teste).
- **CA-012.2** — Dada uma conta sem aceite gravado, então o login e o perfil funcionam.
- **CA-012.3** — Dados dois locadores com imóvel, inquilino, contrato, parcelas, PDF e link de senha,
  quando o script de exclusão roda para um, então nada dele resta em nenhuma tabela e os dados do
  outro continuam iguais.
- **CA-012.4** — A versão gravada pelo backend é igual à exibida em `/termos` e `/privacidade`.

Telas:

- **CA-012.5** — Visitante abre `/termos` e `/privacidade` pelo rodapé da página inicial; locador
  logado também as abre, sem sair da conta.
- **CA-012.6** — Em "Criar conta", a frase do aceite aparece e cada link abre a página certa em outra
  aba, mantendo o que já foi digitado.
- **CA-012.7** — A política mostra a seção do responsável, o e-mail de contato, Fly.io, Neon e
  Resend, a seção da transferência para os EUA e o direito de reclamar à ANPD.
- **CA-012.8** — Ao abrir a página inicial, o cadastro e o painel, o navegador não faz nenhuma
  requisição a outro domínio, e os textos usam a Plus Jakarta Sans.
- **CA-012.9** — Em 360 px de largura, as duas páginas não têm rolagem lateral.

## Para publicar

Passos manuais, fora do validador:

1. ~~Criar a caixa de e-mail de contato e testar o **recebimento**.~~ Feito em 2026-12-18: o
   `contato@zealuguel.com.br` recebe e responde.
2. Conferir, nos contratos de Fly.io, Neon e Resend, como cobrem a transferência de dados do Brasil. A
   Resolução 19/2024 deu 12 meses, já vencidos, para adotar as cláusulas-padrão da ANPD. O contrato do
   Resend cita as da União Europeia, mas não as brasileiras; os da Fly.io e do Neon não foram lidos por
   completo. Levar o ponto à revisão jurídica.
3. ~~Conferir no painel do Neon por quanto tempo o histórico do banco é mantido e escrever esse prazo
   na política.~~ Feito em 2026-12-18: 6 horas (*Settings → Instant restore*, plano gratuito). Se o
   plano ou a janela mudarem, atualizar `backupRetention` em `legal-info.ts` e a versão dos textos.
4. Revisão jurídica dos dois textos (decisão 6).
5. Voltar a mostrar nome empresarial, CNPJ e endereço nas duas páginas (R-012.11) e atualizar a data
   da versão. Obrigatório antes do lançamento público: a LGPD (art. 9º, III) pede a identificação do
   controlador e o Decreto 7.962/2013 (art. 2º), o nome e o CPF/CNPJ de quem oferece o serviço.

## Decisões

Respondidas em 2026-12-16 (todas as recomendações aprovadas):

1. Quem opera será uma empresa: CNPJ aberto antes do lançamento, com o tipo definido com um contador.
   Até lá, as páginas ficam sem nome, CNPJ e endereço (decisão 7) → R-012.11, Para publicar.
2. Um só e-mail, `contato@zealuguel.com.br`, para suporte e privacidade. A ANPD dispensa o agente de
   pequeno porte de indicar encarregado, desde que mantenha um canal para os titulares (Resolução
   2/2022, art. 11) → R-012.9.
3. Exclusão e cópia dos dados por e-mail no lançamento; pela tela, em spec seguinte → R-012.9, R-012.10.
4. Aceite por frase junto ao botão, com versão e momento gravados → R-012.6, R-012.7.
5. Dados guardados enquanto a conta existir, porque o histórico serve ao imposto de renda → R-012.3.
6. Revisão pontual por advogado antes do lançamento público; a homologação segue sem ela → Para
   publicar.

Respondida em 2026-12-18:

7. Na fase inicial, as páginas não vinculam o serviço a um CPF ou CNPJ: saem nome, CNPJ e endereço, e
   fica o e-mail de contato. Voltam com o CNPJ → R-012.11, Para publicar.

## Tarefas

- [x] **T-012.1** — Fonte servida pelo próprio sistema e remoção dos links do Google no `index.html`.
  Critérios: CA-012.8.
- [x] **T-012.2** — Aceite no backend: migração V9, versão vigente e gravação no cadastro. Critérios:
  CA-012.1, CA-012.2.
- [x] **T-012.3** — Exclusão de conta: `scripts/delete-owner.sql`, com teste no Postgres, e
  `docs/operacao/pedidos-de-titulares.md` (confirmar quem pede, copiar, corrigir e excluir os dados).
  Critérios: CA-012.3.
- [x] **T-012.4** — Página `/termos`: estrutura comum das duas páginas (versão, índice, celular), dados
  do responsável em um só lugar e a redação dos termos (R-012.2). Pronta quando o texto cobre todos os
  itens da regra e você o leu.
- [x] **T-012.5** — Página `/privacidade`: redação da política (R-012.3 a R-012.5), com a seção da
  transferência para os EUA. Critérios: CA-012.4, CA-012.7, CA-012.9.
- [x] **T-012.6** — Links: frase do aceite em "Criar conta", rodapés da página inicial e da área do
  locador, e ajuste do rodapé na spec 009. Critérios: CA-012.5, CA-012.6.
- [x] **T-012.7** — Fechamento: `scripts/validate-spec.sh 012` e `009` passam, com as telas. Os passos
  de "Para publicar" continuam pendentes no `AGENTS.md`, porque dependem do CNPJ e do advogado.

## Referências

- [LGPD, Lei 13.709/2018](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm), arts. 9º, 18 e 19
- [Resolução CD/ANPD nº 2/2022](https://www.normasbrasil.com.br/norma/resolucao-2-2022_426801.html), arts. 2º, 3º, 11 e 14
- [Resolução CD/ANPD nº 19/2024](https://www.in.gov.br/en/web/dou/-/resolucao-cd/anpd-n-19-de-23-de-agosto-de-2024-580095396), art. 17
- [Marco Civil, Lei 12.965/2014](https://planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm), arts. 7º e 15
- [DPA](https://resend.com/legal/dpa) e [subcontratados](https://resend.com/legal/subprocessors) do Resend; [subcontratados da Fly.io](https://fly.io/legal/sub-processors/)

## Histórico

- 2026-12-16 — rascunho.
- 2026-12-16 — decisões respondidas; spec aprovada e dividida em 7 tarefas.
- 2026-12-16 — implementada; `scripts/validate-spec.sh 012` (9 critérios) e `009` (6) passam. Os
  passos de "Para publicar" continuam pendentes. Os marcadores cobrem também o prazo das cópias do Neon
  e a base contratual da transferência para os EUA.
- 2026-12-18 — decisão 7: sem nome, CPF/CNPJ e endereço do responsável até o CNPJ existir; versão dos
  textos passa a 2026-12-18.
- 2026-12-18 — "Para publicar", passo 1: caixa de contato criada e recebimento testado.
- 2026-12-18 — "Para publicar", passo 3: cópias do Neon guardadas por 6 horas, escrito na política.
- 2026-12-21 — spec 013: textos passam a dizer que o uso é gratuito e por convite; versão 2026-12-21. Não há mais
  lançamento público nem CNPJ previstos; os links legais do visitante ficam no rodapé do login.
- 2026-12-21 — "Para publicar", passo 2: a política deixa de ter marcador pendente. A base da transferência passa a
  ser a execução do contrato (LGPD, art. 33, IX, e art. 7º, V), e o texto diz que os termos dos provedores não
  incluem as cláusulas-padrão brasileiras. Não verificado: a íntegra da Resolução 19/2024 e dos contratos de dados
  da Fly.io e do Neon. A base é discutível para os dados dos inquilinos, e não houve revisão jurídica.
