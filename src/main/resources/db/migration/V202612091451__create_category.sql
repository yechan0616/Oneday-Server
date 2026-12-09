create table category
(
    id          uuid primary key,
    user_id     uuid        not null,
    type        varchar(10) not null,
    default_key varchar(30),
    name        varchar(20),
    sort_order  integer     not null,
    created_at  timestamptz not null,
    updated_at  timestamptz not null,
    constraint category_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint category_type_check check (type in ('EXPENSE', 'INCOME')),
    constraint category_default_key_check check (default_key ~ '^[a-z_]{1,30}$'),
    constraint category_name_check check (name is null or length(btrim(name)) between 1 and 20),
    constraint category_key_or_name_check check (default_key is not null or name is not null),
    constraint category_sort_order_check check (sort_order >= 0),
    constraint category_user_type_default_key_key unique (user_id, type, default_key)
);

create unique index category_user_type_name_key on category (user_id, type, lower(name));
create index category_user_type_sort_order_idx on category (user_id, type, sort_order);
