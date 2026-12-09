create table app_user
(
    id         uuid primary key,
    apple_sub  varchar(255) not null,
    name       varchar(20),
    created_at timestamptz  not null,
    updated_at timestamptz  not null,
    constraint app_user_apple_sub_key unique (apple_sub),
    constraint app_user_apple_sub_check check (length(btrim(apple_sub)) > 0),
    constraint app_user_name_check check (name is null or length(btrim(name)) between 1 and 20)
);

create table user_session
(
    id           uuid primary key,
    user_id      uuid        not null,
    token_hash   bytea       not null,
    last_used_at timestamptz not null,
    expires_at   timestamptz not null,
    created_at   timestamptz not null,
    updated_at   timestamptz not null,
    constraint user_session_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint user_session_token_hash_key unique (token_hash),
    constraint user_session_token_hash_check check (octet_length(token_hash) = 32)
);

create index user_session_user_id_idx on user_session (user_id);
create index user_session_expires_at_idx on user_session (expires_at);
