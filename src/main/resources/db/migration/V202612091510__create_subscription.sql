create table subscription
(
    id           uuid primary key,
    user_id      uuid        not null,
    category_id  uuid        not null,
    name         varchar(40) not null,
    amount       bigint      not null,
    cycle        varchar(10) not null,
    billing_day  integer     not null,
    start_date   date        not null,
    auto_pay     boolean     not null,
    active       boolean     not null,
    resumed_on   date,
    created_at   timestamptz not null,
    updated_at   timestamptz not null,
    constraint subscription_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint subscription_category_fk foreign key (category_id) references category (id) on delete restrict,
    constraint subscription_name_check check (length(btrim(name)) between 1 and 40),
    constraint subscription_amount_check check (amount between 1 and 1000000000),
    constraint subscription_cycle_check check (cycle in ('MONTHLY', 'YEARLY')),
    constraint subscription_billing_day_check check (billing_day between 1 and 31)
);

create index subscription_user_id_idx on subscription (user_id);
create index subscription_active_idx on subscription (active);
create index subscription_category_id_idx on subscription (category_id);

create table subscription_payment
(
    id              uuid primary key,
    subscription_id uuid        not null,
    billing_date    date        not null,
    amount          bigint      not null,
    transaction_id  uuid,
    created_at      timestamptz not null,
    updated_at      timestamptz not null,
    constraint subscription_payment_subscription_fk foreign key (subscription_id)
        references subscription (id) on delete cascade,
    constraint subscription_payment_transaction_fk foreign key (transaction_id)
        references transaction (id) on delete set null,
    constraint subscription_payment_amount_check check (amount between 1 and 1000000000),
    constraint subscription_payment_subscription_billing_date_key unique (subscription_id, billing_date),
    constraint subscription_payment_transaction_id_key unique (transaction_id)
);

create index subscription_payment_billing_date_idx on subscription_payment (billing_date);
