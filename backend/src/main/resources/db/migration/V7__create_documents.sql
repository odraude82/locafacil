-- Arquivos enviados pelo locador (spec 004b). Metadados aqui; o conteúdo em document_contents, para que
-- listar documentos nunca carregue os bytes (R-004b.7).
create table documents (
    id            bigint generated always as identity primary key,
    owner_id      bigint       not null references owners (id),
    kind          varchar(30)  not null check (kind in ('LEASE_CONTRACT')),
    filename      varchar(255) not null,
    content_type  varchar(100) not null,
    size_bytes    integer      not null check (size_bytes between 1 and 10485760),
    created_at    timestamptz  not null
);

create index ix_documents_owner_id on documents (owner_id);

create table document_contents (
    document_id  bigint primary key references documents (id) on delete cascade,
    content      bytea  not null
);

-- PDF do contrato: nenhum ou um (R-004b.1).
alter table leases add column document_id bigint references documents (id);
create unique index ux_leases_document_id on leases (document_id);
