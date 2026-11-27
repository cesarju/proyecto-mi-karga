-- MiKarga - Pruebas de reglas de negocio.
-- 1. La carga no puede exceder la capacidad del vehiculo.
-- 2. Un vehiculo y un conductor no pueden tener dos cargas activas.

begin;

create or replace function public.assert_true(p_condition boolean, p_message text)
returns void
language plpgsql
as $$
begin
    if p_condition is not true then
        raise exception 'ASSERT FAILED: %', p_message;
    end if;
    raise notice 'PASS: %', p_message;
end;
$$;

create or replace function public.assert_throws(p_sql text, p_sqlstate text, p_message text)
returns void
language plpgsql
as $$
declare
    v_state text;
begin
    begin
        execute p_sql;
    exception when others then
        get stacked diagnostics v_state = returned_sqlstate;
        if v_state <> p_sqlstate then
            raise exception 'ASSERT FAILED: % (expected %, got %)', p_message, p_sqlstate, v_state;
        end if;
        raise notice 'PASS: %', p_message;
        return;
    end;
    raise exception 'ASSERT FAILED: % (no exception raised)', p_message;
end;
$$;

-- ---------------------------------------------------------------------------
-- Capacidad de la carga.
-- ---------------------------------------------------------------------------
insert into public.loads (id, vehicle_id, driver_id, status) values
    ('80000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'pending');

-- Pedido de 2000 unidades de 1.030 kg = 2060 kg (capacidad del vehiculo: 1500 kg).
insert into public.orders (id, store_id, status, requested_by) values
    ('81000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001',
     'approved', 'uid_store_001');
insert into public.order_items (id, order_id, product_id, qty) values
    ('82000000-0000-4000-8000-000000000001', '81000000-0000-4000-8000-000000000001',
     '20000000-0000-4000-8000-000000000001', 2000);

select public.assert_throws(
    $sql$
        update public.orders set load_id = '80000000-0000-4000-8000-000000000001'
        where id = '81000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza una carga que excede la capacidad del vehiculo'
);

-- Pedido valido: 1000 unidades de 1.030 kg = 1030 kg.
insert into public.orders (id, store_id, load_id, status, requested_by) values
    ('81000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000002',
     '80000000-0000-4000-8000-000000000001', 'approved', 'uid_store_002');
insert into public.order_items (id, order_id, product_id, qty) values
    ('82000000-0000-4000-8000-000000000002', '81000000-0000-4000-8000-000000000002',
     '20000000-0000-4000-8000-000000000001', 1000);

select public.assert_true(
    public.load_total_weight_kg('80000000-0000-4000-8000-000000000001') = 1030,
    'calcula el peso total de la carga'
);

-- Agregar 500 unidades de queso (1.050 kg) lleva la carga a 1555 kg.
select public.assert_throws(
    $sql$
        insert into public.order_items (order_id, product_id, qty)
        values ('81000000-0000-4000-8000-000000000002',
                '20000000-0000-4000-8000-000000000006', 500)
    $sql$,
    '23514',
    'rechaza items que exceden la capacidad de la carga'
);

select public.assert_true(
    public.load_total_weight_kg('80000000-0000-4000-8000-000000000001') = 1030,
    'la carga conserva su peso tras el rechazo'
);

-- ---------------------------------------------------------------------------
-- Cargas activas unicas por vehiculo y por conductor.
-- ---------------------------------------------------------------------------
insert into public.loads (id, vehicle_id, driver_id, status) values
    ('80000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'assigned');

select public.assert_throws(
    $sql$
        insert into public.loads (vehicle_id, driver_id, status)
        values ('30000000-0000-4000-8000-000000000001', 'uid_driver_002', 'assigned')
    $sql$,
    '23505',
    'rechaza dos cargas activas para el mismo vehiculo'
);

select public.assert_throws(
    $sql$
        insert into public.loads (vehicle_id, driver_id, status)
        values ('30000000-0000-4000-8000-000000000002', 'uid_driver_001', 'in_transit')
    $sql$,
    '23505',
    'rechaza dos cargas activas para el mismo conductor'
);

-- Al completar la carga, el vehiculo y el conductor quedan libres.
update public.loads set status = 'completed'
where id = '80000000-0000-4000-8000-000000000002';

insert into public.loads (id, vehicle_id, driver_id, status) values
    ('80000000-0000-4000-8000-000000000003', '30000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'assigned');

select public.assert_true(
    (select count(*) from public.loads
     where vehicle_id = '30000000-0000-4000-8000-000000000001'
       and status in ('assigned', 'in_transit')) = 1,
    'permite una nueva carga activa cuando la anterior finalizo'
);

rollback;
