create table properties (
    id            bigint generated always as identity primary key,
    owner_id      bigint        not null references owners (id),
    nickname      varchar(80),
    type          varchar(20)   not null,
    street        varchar(150)  not null,
    number        varchar(20)   not null,
    complement    varchar(80),
    neighborhood  varchar(80),
    city          varchar(80)   not null,
    state         varchar(2)    not null,
    zip_code      varchar(8),
    iptu_amount   numeric(12, 2),
    condo_amount  numeric(12, 2),
    active        boolean       not null default true,
    created_at    timestamptz   not null,
    constraint ck_properties_iptu_amount check (iptu_amount >= 0),
    constraint ck_properties_condo_amount check (condo_amount >= 0)
);

create index ix_properties_owner_id on properties (owner_id);
