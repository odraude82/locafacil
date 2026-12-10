# Spec 004b — PDF do contrato

- **Status:** Rascunho
- **Item do escopo:** v0, item 4 do `AGENTS.md` (parte "upload do PDF", adiada na spec 004)
- **Depende de:** 004 — contratos
- **É base para:** v1 — portal do inquilino (download do contrato) e comprovantes de pagamento

## Objetivo

O locador guarda junto do contrato o PDF assinado, para achá-lo sem procurar no e-mail ou no
WhatsApp. É o primeiro arquivo que o sistema guarda; a tabela `documents` criada aqui serve depois
para os comprovantes e recibos do v1.

## Fora do escopo

- **Download pelo inquilino**: v1, no portal do inquilino (item 11).
- **Comprovantes de pagamento e recibos**: v1. Com eles o volume de arquivos cresce, e a decisão de
  levar os arquivos do banco para um armazenamento de objetos (S3, R2) volta à mesa.
- **Vários arquivos por contrato** (aditivos, vistoria, documentos do inquilino) e **histórico de
  versões**: um contrato tem no máximo um PDF.
- **Imagens e outros formatos** (foto do contrato, Word): só PDF.
- **Antivírus, OCR e leitura dos dados do PDF** (preencher o formulário a partir do arquivo).
- **Assinatura digital**: fora do escopo do produto.

## Regras de negócio

- **R-004b.1 — Um PDF por contrato.** O contrato tem nenhum ou um PDF. O PDF é opcional: o contrato
  funciona sem ele.
- **R-004b.2 — Só PDF.** O arquivo é aceito se começar com os bytes `%PDF-`. Extensão e
  `Content-Type` enviados pelo navegador não bastam.
- **R-004b.3 — Tamanho.** Até 10 MB (10.485.760 bytes); arquivo vazio é recusado (decisão 2).
- **R-004b.4 — Nome do arquivo.** Guarda o nome original, sem caminho (só o que vem depois da
  última `/` ou `\`), sem caracteres de controle, com até 255 caracteres. Sem nome, vira
  `contrato.pdf`.
- **R-004b.5 — Substituir e remover.** Enviar um PDF para contrato que já tem um substitui o
  anterior, que é apagado. Remover apaga o arquivo. Não há histórico (decisão 4).
- **R-004b.6 — Contrato encerrado.** Também pode ter o PDF enviado, trocado, removido e visto
  (decisão 5).
- **R-004b.7 — Onde fica o arquivo.** No próprio Postgres, coluna `bytea`, numa tabela separada dos
  metadados, para que listar contratos e documentos nunca carregue o conteúdo (decisão 1). O
  arquivo é gravado e apagado na mesma transação que o liga ao contrato: não sobra arquivo órfão.
- **R-004b.8 — Ver o PDF.** O PDF abre no navegador (em nova aba), com o nome original para quem
  quiser baixar (decisão 6). A resposta vai com `Content-Type: application/pdf` e
  `X-Content-Type-Options: nosniff`.
- **R-004b.9 — Posse.** Só o locador dono do contrato envia, vê ou remove o PDF. Contrato de outro
  locador responde 404, como em todo o sistema.
- **R-004b.10 — Dados pessoais.** O contrato tem dados pessoais do inquilino: o nome do arquivo e o
  conteúdo nunca vão para os logs.

## Dados

Migração `V7__create_documents.sql`.

Tabela `documents` (metadados; também usada no v1):

| Coluna | Tipo | Obrigatório | Observação |
|---|---|---|---|
| `id` | `bigint` identity | sim | |
| `owner_id` | `bigint` FK `owners` | sim | índice |
| `kind` | `varchar(30)` | sim | `LEASE_CONTRACT` (v1: comprovante, recibo) |
| `filename` | `varchar(255)` | sim | R-004b.4 |
| `content_type` | `varchar(100)` | sim | `application/pdf` |
| `size_bytes` | `integer` | sim | 1 a 10.485.760 |
| `created_at` | `timestamptz` | sim | |

Tabela `document_contents` (o arquivo em si):

| Coluna | Tipo | Obrigatório | Observação |
|---|---|---|---|
| `document_id` | `bigint` PK, FK `documents` | sim | `on delete cascade` |
| `content` | `bytea` | sim | |

Em `leases`: `document_id bigint` FK `documents`, opcional (já previsto no `AGENTS.md`).

A coluna `storage_key` do modelo do `AGENTS.md` não entra agora: ela só faz sentido quando os
arquivos saírem do banco, e entra com essa mudança.

Configuração: `spring.servlet.multipart.max-file-size=10MB` e `max-request-size=11MB` (o padrão do
Spring é 1 MB).

## API

| Método | Rota | Corpo / parâmetros | Respostas |
|---|---|---|---|
| `PUT` | `/api/v1/leases/{id}/document` | `multipart/form-data`, campo `file` | 200 `{ filename, sizeBytes, uploadedAt }`, 400, 404, 413 |
| `GET` | `/api/v1/leases/{id}/document` | | 200 o PDF, 404 |
| `DELETE` | `/api/v1/leases/{id}/document` | | 204, 404 |

A resposta do contrato (`GET /api/v1/leases`, `GET /api/v1/leases/{id}`) ganha
`document: { filename, sizeBytes, uploadedAt } | null`, sem o conteúdo.

O `GET` do PDF responde com `Content-Disposition: inline; filename="…"; filename*=UTF-8''…` (nome
codificado, para acentos e aspas não quebrarem o cabeçalho).

Erros:

| Código | HTTP | Mensagem |
|---|---|---|
| `LEASE_NOT_FOUND` | 404 | Contrato não encontrado. |
| `DOCUMENT_NOT_FOUND` | 404 | Este contrato não tem PDF. |
| `DOCUMENT_REQUIRED` | 400 | Escolha o arquivo do contrato. |
| `DOCUMENT_NOT_PDF` | 400 | O arquivo precisa ser um PDF. |
| `DOCUMENT_TOO_LARGE` | 413 | O arquivo pode ter até 10 MB. |

## Telas

- **Formulário do contrato** (novo e edição), nova seção "Contrato assinado (PDF)", opcional
  (decisão 3):
  - sem PDF: botão "Escolher PDF" e a dica "Opcional. PDF de até 10 MB.";
  - arquivo escolhido ou já enviado: nome e tamanho ("contrato-ana.pdf · 1,2 MB"), com "Ver" (só
    quando já enviado), "Trocar" e "Remover";
  - arquivo que não é PDF ou passa de 10 MB: a mensagem da tabela de erros aparece na hora, sem
    enviar nada;
  - **novo contrato:** o PDF escolhido é enviado logo depois de salvar o contrato. Se o envio falhar,
    o contrato continua salvo e o formulário abre em modo de edição com "O contrato foi salvo, mas o
    PDF não foi enviado: <motivo>.";
  - **edição:** o PDF é enviado (ou removido) junto com "Salvar".
  - "Remover" num PDF já enviado pede confirmação: "O PDF será apagado."
- **Lista de contratos:** contrato com PDF ganha a ação "Ver PDF", que abre o arquivo em nova aba.

## Critérios de aceite

Backend (integração):

- **CA-004b.1** — Dado um contrato sem PDF, quando o locador envia um PDF válido, então recebe 200
  com nome e tamanho, e o contrato (lista e detalhe) passa a trazer `document` com `filename`,
  `sizeBytes` e `uploadedAt`, sem o conteúdo.
- **CA-004b.2** — O `GET` do PDF devolve exatamente os bytes enviados, com
  `Content-Type: application/pdf`, `Content-Disposition` inline com o nome e
  `X-Content-Type-Options: nosniff`.
- **CA-004b.3** — Arquivo que não começa com `%PDF-` (mesmo chamado `.pdf` e enviado como
  `application/pdf`) responde 400 `DOCUMENT_NOT_PDF`; sem arquivo ou com arquivo vazio, 400
  `DOCUMENT_REQUIRED`. Nada é gravado.
- **CA-004b.4** — Arquivo com mais de 10 MB responde 413 `DOCUMENT_TOO_LARGE`; com exatamente
  10 MB é aceito.
- **CA-004b.5** — Enviar outro PDF substitui o anterior: o `GET` devolve o novo, e o anterior não
  existe mais em `documents` nem em `document_contents`.
- **CA-004b.6** — Remover o PDF responde 204; o contrato volta com `document = null`, o `GET`
  responde 404 `DOCUMENT_NOT_FOUND` e as linhas do arquivo são apagadas.
- **CA-004b.7** — Contrato encerrado aceita envio, leitura e remoção do PDF.
- **CA-004b.8** — Nome com caminho, acentos e aspas (`../pastas/Contrato "São Paulo".pdf`) é guardado
  sem o caminho (`Contrato "São Paulo".pdf`) e volta corretamente no `Content-Disposition`
  (`filename*` em UTF-8).
- **CA-004b.9** — Contrato de outro locador responde 404 `LEASE_NOT_FOUND` nas três rotas, sem
  revelar se tem PDF; sem sessão, 401.

Telas:

- **CA-004b.10** — Ao cadastrar um contrato com um PDF escolhido, depois de salvar o contrato
  aparece na lista com "Ver PDF", que abre o arquivo em nova aba.
- **CA-004b.11** — Na edição, "Trocar" envia outro PDF ao salvar; "Remover", confirmado, tira o PDF
  e "Ver PDF" some da lista.
- **CA-004b.12** — Escolher um arquivo que não é PDF ou que passa de 10 MB mostra a mensagem na hora,
  sem enviar nada.
- **CA-004b.13** — Se o envio do PDF falhar depois de criar o contrato, o contrato fica salvo e o
  formulário abre em edição com "O contrato foi salvo, mas o PDF não foi enviado: …".

## Decisões em aberto

1. **Onde guardar os arquivos?** No próprio Postgres, em S3/R2 ou no disco do servidor.
   **Recomendação:** Postgres, coluna `bytea` em tabela separada dos metadados (conversa de
   2026-12-10). Não traz infraestrutura nova, entra no mesmo backup e na mesma transação, e o volume
   de PDFs de contrato é pequeno. O disco do servidor não serve: no Railway, Render e Fly.io ele é
   apagado a cada deploy. A decisão é revista no v1, com os comprovantes.
2. **Limite de tamanho.** 5 MB, 10 MB ou 20 MB. **Recomendação:** 10 MB. Um contrato digitalizado
   costuma ter de 100 KB a 3 MB, e 10 MB cobre scans pesados sem deixar o banco crescer demais (o
   JDBC carrega o arquivo inteiro na memória).
3. **Onde enviar o PDF?** No formulário do contrato (novo e edição), ou só depois, numa ação da
   lista. **Recomendação:** no formulário, opcional. Quem já tem o PDF em mãos resolve tudo de uma
   vez, e quem não tem não perde tempo (meta de onboarding de 5 minutos).
4. **Substituir e remover?** Permitir trocar e apagar o PDF, sem histórico; ou guardar as versões
   anteriores. **Recomendação:** trocar e apagar, sem histórico. Aditivos e versões ficam fora do
   escopo.
5. **Contrato encerrado.** Permitir tudo (enviar, trocar, remover, ver), ou só ver.
   **Recomendação:** permitir tudo. O PDF é um registro: o locador pode digitalizar o contrato
   antigo depois de encerrado.
6. **Ver ou baixar?** Abrir no navegador (`inline`, em nova aba) ou forçar o download.
   **Recomendação:** abrir no navegador. Funciona bem no computador e no celular, e o leitor de PDF
   do navegador já tem o botão de baixar.

## Histórico

- 2026-12-10 — rascunho.
