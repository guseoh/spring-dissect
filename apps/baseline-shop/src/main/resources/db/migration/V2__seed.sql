-- 고정 시드. 난수를 쓰지 않아 어느 환경에서든 같은 행이 만들어진다.
insert into customer (name)
select 'customer-' || g from generate_series(1, 100) g order by g;

insert into product (name, price, stock)
select 'product-' || g, 1000 + (g * 37) % 50000, 1000
from generate_series(1, 1000) g order by g;

insert into orders (customer_id, status, created_at)
select 1 + (g * 7) % 100, 'PLACED', timestamptz '2026-01-01 00:00:00+00' + g * interval '1 minute'
from generate_series(1, 2000) g order by g;

insert into order_item (order_id, product_id, quantity, unit_price)
select o.g, p.id, 1 + (o.g + i.n) % 3, p.price
from generate_series(1, 2000) o(g)
         cross join generate_series(1, 3) i(n)
         join product p on p.id = 1 + (o.g * 13 + i.n * 101) % 1000
order by o.g, i.n;
