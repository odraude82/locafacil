-- Exclui a conta de um locador e tudo o que é dele (spec 012, R-012.10).
-- Passo a passo: docs/operacao/pedidos-de-titulares.md
--
--   Conferir, sem apagar:  psql "$URL" -v email=fulano@exemplo.com -f scripts/delete-owner.sql
--   Apagar de verdade:     psql "$URL" -v email=fulano@exemplo.com -v confirmar=sim -f scripts/delete-owner.sql
--
-- Tabela nova com dados do locador entra aqui. Se faltar alguma, a chave estrangeira impede a exclusão
-- e o teste CA-012.3 falha.
\set ON_ERROR_STOP on

\if :{?email}
\else
    \warn 'Informe o e-mail da conta: -v email=...'
    select 1 / 0 as email_nao_informado;
\endif

begin;

create temp table target on commit drop as
    select id from owners where email = lower(trim(:'email'));

do $$
begin
    if (select count(*) from target) <> 1 then
        raise exception 'Nenhuma conta com este e-mail.';
    end if;
end $$;

-- Impede gravações da conta enquanto ela é apagada.
select id as conta from owners where id in (select id from target) for update;

\echo 'Registros da conta:'
select 'imóveis' as tabela, count(*) as registros from properties where owner_id in (select id from target)
union all select 'inquilinos', count(*) from tenants where owner_id in (select id from target)
union all select 'contratos', count(*) from leases where owner_id in (select id from target)
union all select 'parcelas', count(*) from charges where owner_id in (select id from target)
union all select 'documentos', count(*) from documents where owner_id in (select id from target)
union all select 'links de senha', count(*) from password_reset_tokens where owner_id in (select id from target);

delete from charges where owner_id in (select id from target);
delete from leases where owner_id in (select id from target);
delete from documents where owner_id in (select id from target); -- leva junto document_contents
delete from tenants where owner_id in (select id from target);
delete from properties where owner_id in (select id from target);
delete from password_reset_tokens where owner_id in (select id from target);
delete from owners where id in (select id from target);

\if :{?confirmar}
    commit;
    \echo 'Conta excluída. Reinicie o sistema para encerrar as sessões abertas.'
\else
    rollback;
    \echo 'Nada foi apagado. Para excluir, rode de novo com -v confirmar=sim'
\endif
