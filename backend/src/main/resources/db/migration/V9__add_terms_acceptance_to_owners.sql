-- Aceite dos termos de uso no cadastro (spec 012). Nulo nas contas anteriores.
alter table owners
    add column terms_version varchar(10),
    add column terms_accepted_at timestamptz,
    add constraint ck_owners_terms_complete check ((terms_version is null) = (terms_accepted_at is null));
