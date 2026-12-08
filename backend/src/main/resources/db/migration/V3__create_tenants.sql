create table tenants (
    id             bigint generated always as identity primary key,
    owner_id       bigint       not null references owners (id),
    name           varchar(120) not null,
    -- AES-256-GCM, formato "v1:<base64>"; nunca gravar o CPF em claro.
    cpf_encrypted  varchar(100),
    email          varchar(254),
    phone          varchar(16),
    active         boolean      not null default true,
    created_at     timestamptz  not null
);

create index ix_tenants_owner_id on tenants (owner_id);
