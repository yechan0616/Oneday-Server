create table transaction
(
    id              uuid primary key,
    user_id         uuid        not null,
    category_id     uuid        not null,
    type            varchar(10) not null,
    amount          bigint      not null,
    occurred_at     timestamptz not null,
    title           varchar(40),
    memo            varchar(500),
    idempotency_key varchar(64),
    request_hash    bytea,
    created_at      timestamptz not null,
    updated_at      timestamptz not null,
    constraint transaction_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint transaction_category_fk foreign key (category_id) references category (id) on delete restrict,
    constraint transaction_type_check check (type in ('EXPENSE', 'INCOME')),
    constraint transaction_amount_check check (amount between 1 and 1000000000),
    constraint transaction_title_check check (title is null or length(btrim(title)) between 1 and 40),
    constraint transaction_memo_check check (memo is null or length(btrim(memo)) between 1 and 500),
    constraint transaction_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{1,64}$'),
    constraint transaction_request_hash_check check (
        (idempotency_key is null and request_hash is null)
            or (idempotency_key is not null and octet_length(request_hash) = 32)
        ),
    constraint transaction_user_idempotency_key_key unique (user_id, idempotency_key)
);

create index transaction_user_occurred_at_idx on transaction (user_id, occurred_at desc, id desc);
create index transaction_user_category_occurred_at_idx on transaction (user_id, category_id, occurred_at);
create index transaction_category_id_idx on transaction (category_id);
