-- Parcela paga tem data e valor do pagamento; as demais, nenhum dos dois (spec 007, R-007.7).
alter table charges add constraint ck_charges_payment check (
    (status = 'PAID' and paid_at is not null and paid_amount is not null)
    or (status <> 'PAID' and paid_at is null and paid_amount is null));
