create table charges (
    id               bigint generated always as identity primary key,
    owner_id         bigint        not null references owners (id),
    lease_id         bigint        not null references leases (id),
    reference_month  date          not null check (extract(day from reference_month) = 1),
    period_start     date          not null,
    period_end       date          not null,
    due_date         date          not null,
    rent_amount      numeric(12,2) not null,
    condo_amount     numeric(12,2) not null,
    iptu_amount      numeric(12,2) not null,
    amount           numeric(12,2) not null,
    status           varchar(10)   not null check (status in ('PENDING', 'PAID', 'CANCELED')),
    paid_at          date,
    paid_amount      numeric(12,2),
    created_at       timestamptz   not null,
    -- Uma parcela por competência em cada contrato (spec 005, R-005.2).
    constraint uq_charges_lease_reference_month unique (lease_id, reference_month)
);

create index ix_charges_owner_due_date on charges (owner_id, due_date);
