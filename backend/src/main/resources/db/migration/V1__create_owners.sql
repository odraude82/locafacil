create table owners (
    id            bigint generated always as identity primary key,
    name          varchar(120) not null,
    email         varchar(254) not null,
    password_hash varchar(100) not null,
    pix_key_type  varchar(10),
    pix_key       varchar(77),
    created_at    timestamptz  not null,
    constraint uq_owners_email unique (email),
    constraint ck_owners_pix_key_complete check ((pix_key is null) = (pix_key_type is null))
);
