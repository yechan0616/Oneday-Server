-- Local profile only. Every row is idempotent so the script can rerun when it changes.
-- Times are relative to when it runs (and never in the future), so "today" always has transactions.

insert into app_user (id, apple_sub, name, created_at, updated_at)
values ('01a25900-0000-7000-8000-000000000001', 'dev:demo', 'Demo', now(), now())
on conflict (apple_sub) do nothing;

insert into category (id, user_id, type, default_key, name, sort_order, created_at, updated_at)
select md5('seed-category-' || k.type || '-' || k.default_key)::uuid, u.id, k.type, k.default_key, null, k.sort_order,
       now(), now()
from app_user u
         cross join (values ('EXPENSE', 'food', 0), ('EXPENSE', 'coffee', 1), ('EXPENSE', 'convenience_store', 2),
                            ('EXPENSE', 'transport', 3), ('EXPENSE', 'housing', 4), ('EXPENSE', 'phone_internet', 5),
                            ('EXPENSE', 'shopping', 6), ('EXPENSE', 'household', 7), ('EXPENSE', 'subscriptions', 8),
                            ('EXPENSE', 'health', 9), ('EXPENSE', 'education', 10), ('EXPENSE', 'leisure', 11),
                            ('EXPENSE', 'other_expense', 12), ('INCOME', 'salary', 0), ('INCOME', 'side_income', 1),
                            ('INCOME', 'investment', 2), ('INCOME', 'refund', 3), ('INCOME', 'allowance', 4),
                            ('INCOME', 'other_income', 5))
    as k(type, default_key, sort_order)
where u.apple_sub = 'dev:demo'
on conflict do nothing;

-- Roughly three months of everyday spending, so the budget suggestion has data right away.
insert into transaction (id, user_id, category_id, type, amount, occurred_at, title, created_at, updated_at)
select md5('seed-transaction-' || p.n || '-' || d.days_ago)::uuid, u.id, c.id, c.type, p.amount,
       least((((now() at time zone 'Asia/Seoul')::date - d.days_ago) + p.at_time) at time zone 'Asia/Seoul', now()),
       p.title, now(), now()
from app_user u
         cross join (values (1, 'coffee', 'Starbucks Korea', 4800, 1, time '08:30'),
                            (2, 'convenience_store', 'GS25', 3200, 2, time '12:40'),
                            (3, 'food', 'Subway', 9500, 3, time '12:10'),
                            (4, 'transport', 'Kakao T', 12400, 5, time '22:15'),
                            (5, 'household', 'Emart', 68000, 7, time '18:30'),
                            (6, 'shopping', 'Musinsa', 89000, 16, time '21:00'))
    as p(n, default_key, title, amount, every_days, at_time)
         cross join generate_series(0, 89) as d(days_ago)
         join category c on c.user_id = u.id and c.default_key = p.default_key
where u.apple_sub = 'dev:demo'
  and d.days_ago % p.every_days = 0
on conflict do nothing;

insert into transaction (id, user_id, category_id, type, amount, occurred_at, title, created_at, updated_at)
select md5('seed-salary-' || m.months_ago)::uuid, u.id, c.id, c.type, 3200000,
       ((date_trunc('month', now() at time zone 'Asia/Seoul') - make_interval(months => m.months_ago))::date + 24
           + time '10:00') at time zone 'Asia/Seoul', 'Salary', now(), now()
from app_user u
         cross join generate_series(1, 3) as m(months_ago)
         join category c on c.user_id = u.id and c.default_key = 'salary'
where u.apple_sub = 'dev:demo'
on conflict do nothing;

-- Payments are not seeded: the startup billing run fills them in, and pays iCloud+ automatically.
insert into subscription (id, user_id, category_id, name, amount, cycle, billing_day, start_date, auto_pay, active,
                          created_at, updated_at)
select md5('seed-subscription-' || s.name)::uuid, u.id, c.id, s.name, s.amount, 'MONTHLY', s.billing_day,
       (date_trunc('month', now() at time zone 'Asia/Seoul') - interval '3 months')::date, s.auto_pay, true, now(),
       now()
from app_user u
         cross join (values ('Netflix', 17000, 5, false),
                            ('YouTube Premium', 14900, 14, false),
                            ('iCloud+', 4400, 20, true))
    as s(name, amount, billing_day, auto_pay)
         join category c on c.user_id = u.id and c.default_key = 'subscriptions'
where u.apple_sub = 'dev:demo'
on conflict do nothing;
