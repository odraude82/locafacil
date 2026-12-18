# Pedidos sobre dados pessoais

Como atender quem escreve para `contato@zealuguel.com.br` pedindo acesso, cópia, correção ou exclusão
dos dados (spec 012, R-012.9 e R-012.10). Prazo: **15 dias** a partir do pedido.

## 1. Quem está pedindo?

- **Locador (tem conta):** o pedido precisa vir do e-mail cadastrado. Se vier de outro, peça que
  escreva pelo e-mail da conta. O remetente pode ser forjado: antes de excluir ou de enviar dados,
  mande uma mensagem **nova** para o e-mail cadastrado e só siga com a confirmação.
- **Inquilino ou outra pessoa citada em um contrato:** quem decide sobre esses dados é o locador.
  Responda que vai encaminhar o pedido e encaminhe ao locador. Não confirme a terceiros se alguém tem
  conta nem envie dados do locador.

Anote em local privado, fora do repositório: data do pedido, o que foi pedido, data da resposta. Sem
copiar os dados pessoais.

## 2. Antes de mexer no banco

Use o `psql` com a conexão do painel do Neon. Digite-a em uma variável, sem gravá-la em arquivo:

```bash
read -rs URL   # cole a conexão (postgresql://...) e tecle Enter
```

## 3. Acesso e cópia

O locador vê quase tudo nas próprias telas e baixa o PDF em "Contratos". Se quiser uma cópia:

```bash
mkdir -m 700 copia && cd copia
EMAIL=fulano@exemplo.com
for t in properties tenants leases charges; do
  echo "copy (select t.* from $t t join owners o on o.id = t.owner_id where o.email = :'email') to stdout with csv header" \
    | psql "$URL" -v ON_ERROR_STOP=1 -v email="$EMAIL" > "$t.csv"
done
echo "copy (select name, email, pix_key_type, pix_key, created_at, terms_version, terms_accepted_at from owners where email = :'email') to stdout with csv header" \
  | psql "$URL" -v ON_ERROR_STOP=1 -v email="$EMAIL" > conta.csv
```

O CPF dos inquilinos sai criptografado (`cpf_encrypted`): apague a coluna antes de enviar e explique que
o CPF completo não é exibido pelo sistema. Envie só para o e-mail cadastrado e apague a pasta depois.

## 4. Correção

O locador corrige nome, chave Pix, imóveis, inquilinos e contratos nas telas. A troca do e-mail da
conta ainda não existe e precisa ser feita no banco, depois de confirmar com os **dois** endereços.

## 5. Exclusão

Avise que não há como desfazer e sugira guardar antes o que servir ao imposto de renda. Com a
confirmação:

```bash
# Mostra o que seria apagado, sem apagar.
psql "$URL" -v email=fulano@exemplo.com -f scripts/delete-owner.sql

# Apaga.
psql "$URL" -v email=fulano@exemplo.com -v confirmar=sim -f scripts/delete-owner.sql

# Encerra as sessões abertas, que ficam na memória (encerra as de todos os locadores).
fly apps restart zealuguel
```

As cópias de segurança do Neon somem em 6 horas (History window do projeto). Responda ao locador que a conta foi excluída.
