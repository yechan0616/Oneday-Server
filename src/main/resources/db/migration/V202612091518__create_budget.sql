create table budget
(
    id         uuid primary key,
    user_id    uuid        not null,
    month      date        not null,
    amount     bigint      not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint budget_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint budget_month_check check (extract(day from month) = 1),
    constraint budget_amount_check check (amount between 1 and 1000000000),
    constraint budget_user_month_key unique (user_id, month)
);

create table budget_suggestion_dismissal
(
    id         uuid primary key,
    user_id    uuid        not null,
    month      date        not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint budget_suggestion_dismissal_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint budget_suggestion_dismissal_month_check check (extract(day from month) = 1),
    constraint budget_suggestion_dismissal_user_month_key unique (user_id, month)
);
