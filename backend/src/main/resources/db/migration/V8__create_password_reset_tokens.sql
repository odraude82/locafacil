-- Links de redefinição de senha (spec 010). A chave é o locador: no máximo um link por conta, e um novo
-- pedido substitui o anterior (R-010.2). Só o hash do token é guardado (R-010.3).
create table password_reset_tokens (
    owner_id    bigint primary key references owners (id) on delete cascade,
    token_hash  varchar(64) not null,
    expires_at  timestamptz not null,
    constraint uq_password_reset_tokens_hash unique (token_hash)
);
