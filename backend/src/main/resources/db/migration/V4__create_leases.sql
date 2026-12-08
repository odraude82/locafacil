create table leases (
    id                    bigint generated always as identity primary key,
    owner_id              bigint        not null references owners (id),
    property_id           bigint        not null references properties (id),
    tenant_id             bigint        not null references tenants (id),
    rent_amount           numeric(12,2) not null check (rent_amount > 0),
    due_day               smallint      not null check (due_day between 1 and 31),
    start_date            date          not null,
    duration_months       smallint      not null check (duration_months between 1 and 120),
    adjustment_index      varchar(10)   not null check (adjustment_index in ('IPCA', 'IGPM', 'NONE')),
    late_fee_pct          numeric(5,2)  check (late_fee_pct between 0 and 100),
    monthly_interest_pct  numeric(5,2)  check (monthly_interest_pct between 0 and 100),
    charge_condo          boolean       not null default false,
    charge_iptu           boolean       not null default false,
    status                varchar(10)   not null check (status in ('ACTIVE', 'ENDED')),
    ended_on              date,
    created_at            timestamptz   not null
);

create index ix_leases_owner_id on leases (owner_id);
create index ix_leases_tenant_id on leases (tenant_id);
-- Um contrato ativo por imóvel (spec 004, R-004.11).
create unique index ux_leases_active_property on leases (property_id) where status = 'ACTIVE';
