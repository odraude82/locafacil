# Specs (desenvolvimento guiado por especificação)

Cada funcionalidade nova começa por uma spec neste diretório. A spec diz **o que** fazer e **como
saber que está pronto**; o código vem depois.

## Fluxo

1. **Spec** — copiar [`TEMPLATE.md`](TEMPLATE.md) para `NNN-nome.md` (ex.: `004-contratos.md`) e
   preencher. Status: `Rascunho`.
2. **Decisões** — o dono do produto responde as "Decisões em aberto". As respostas viram regras
   (R-NNN.k) e critérios de aceite (CA-NNN.k). Status: `Aprovada`. Nada de código antes disso.
3. **Tarefas** — com a spec aprovada, preencher a seção "Tarefas" dela (ver abaixo). Nada de código
   antes disso.
4. **Implementação** — uma tarefa por vez: escrever os testes dos critérios dela (eles falham),
   implementar até passarem, marcar a tarefa e fazer o commit. No fim, `scripts/validate-spec.sh NNN`
   passa. Status: `Implementada`.
5. **PR** — com a spec, os testes e o código. Mudou a regra no caminho? Atualize a spec no mesmo PR.

## Tarefas

A spec diz o que fazer; as tarefas dizem em que ordem. Ficam na própria spec, da 010 em diante.

- Cada tarefa cabe em uma sessão de 1 a 2 horas e deixa o projeto compilando e com os testes verdes.
- Cada uma cita os critérios que entrega. Todo critério da spec aparece em pelo menos uma tarefa;
  tarefa sem critério (ex.: configuração) diz como conferir que está pronta.
- A ordem respeita as dependências: banco e regras, API, telas.
- Formato: `- [ ] **T-010.1** — O que fazer. Critérios: CA-010.1, CA-010.2.`
- Tarefa não cria regra. Se faltar uma, a spec é atualizada primeiro.

## Identificadores

- Regras de negócio: `R-004.1`, `R-004.2`, …
- Critérios de aceite: `CA-004.1`, `CA-004.2`, … Cada um no formato **dado / quando / então** e
  verificável por um teste automatizado.
- Números não são reaproveitados: critério removido fica riscado (`~~CA-004.5~~`) com o motivo.

## Validador

O nome de cada teste começa com o id do critério que ele verifica: `CA-004.3: ...`.

| Camada | Onde | Como marcar |
|---|---|---|
| Backend (unitário e integração) | `backend/src/test/java/...` | Classe com `@Tag("spec-004")`; método com `@DisplayName("CA-004.3: ...")` |
| Frontend unitário (Vitest) | `frontend/src/**/*.spec.ts` | `it('CA-004.3: ...')` |
| Telas (Playwright) | `frontend/e2e/*.e2e.ts` | `test('CA-004.3: ...')` |

Um critério pode ter testes em mais de uma camada (ex.: regra no backend e mensagem na tela).

```bash
scripts/validate-spec.sh 004              # backend + unitários + telas
scripts/validate-spec.sh 004 --skip-e2e   # sem as telas (mais rápido)
```

Para cada `CA-004.k` encontrado na spec, o validador mostra ✅ (todos os testes passaram),
❌ (algum falhou) ou ⚪ (sem teste). A spec só está validada se **todos** forem ✅; o código de
saída é 0 nesse caso e 1 caso contrário.
Se uma camada nem roda (ex.: erro de compilação), o validador avisa com ⚠️ e a spec não passa.
Com `--skip-e2e`, critérios que têm teste de tela aparecem como ⏭️ (pulado) e não reprovam a spec;
antes do PR, rode sem a opção.

Os testes de tela precisam do Postgres e do Mailpit no ar (`docker compose up -d`) e da `CPF_ENCRYPTION_KEY`
(`backend/.env`); o Playwright sobe backend e frontend se ainda não estiverem rodando.
