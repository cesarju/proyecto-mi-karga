-- MiKarga - Pruebas de reglas de negocio.
-- 1. La carga no puede exceder la capacidad del vehiculo.
-- 2. Un vehiculo y un conductor pueden tener una sola carga activa.
-- 3. Las transiciones de estado de la carga son las del dominio.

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

-- Los datos operativos del seed se retiran dentro de la transaccion de prueba.
delete from public.orders where external_id like 'ped-demo-%';
delete from public.loads where external_id like 'car-demo-%';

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
        insert into public.order_items (id, order_id, product_id, qty)
        values ('82000000-0000-4000-8000-000000000003',
                '81000000-0000-4000-8000-000000000002',
                '20000000-0000-4000-8000-000000000006', 500)
    $sql$,
    '23514',
    'rechaza items que exceden la capacidad de la carga'
);

select public.assert_true(
    public.load_total_weight_kg('80000000-0000-4000-8000-000000000001') = 1030,
    'la carga conserva su peso tras el rechazo'
);

-- Cambiar el peso del producto o bajar la capacidad del vehiculo tambien valida.
select public.assert_throws(
    $sql$
        update public.products set weight_kg = 2.000
        where id = '20000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza aumentar el peso de un producto hasta exceder la capacidad'
);
select public.assert_throws(
    $sql$
        update public.vehicles set capacity_kg = 1000
        where id = '30000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza bajar la capacidad del vehiculo por debajo del peso cargado'
);

-- Los pedidos cancelados no consumen capacidad.
update public.orders set status = 'cancelled'
where id = '81000000-0000-4000-8000-000000000002';
select public.assert_true(
    public.load_total_weight_kg('80000000-0000-4000-8000-000000000001') = 0,
    'los pedidos cancelados no cuentan para la capacidad'
);

-- ---------------------------------------------------------------------------
-- Cargas activas unicas por vehiculo y por conductor (incluye pending/prepared).
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        insert into public.loads (vehicle_id, driver_id, status)
        values ('30000000-0000-4000-8000-000000000001', 'uid_driver_002', 'pending')
    $sql$,
    '23505',
    'rechaza dos cargas pending para el mismo vehiculo'
);
select public.assert_throws(
    $sql$
        insert into public.loads (vehicle_id, driver_id, status)
        values ('30000000-0000-4000-8000-000000000002', 'uid_driver_001', 'pending')
    $sql$,
    '23505',
    'rechaza dos cargas pending para el mismo conductor'
);

-- ---------------------------------------------------------------------------
-- Transiciones validas del estado de carga.
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        update public.loads set status = 'in_transit'
        where id = '80000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza pending -> in_transit'
);

update public.loads set status = 'prepared'
where id = '80000000-0000-4000-8000-000000000001';
select public.assert_throws(
    $sql$
        insert into public.loads (vehicle_id, driver_id, status)
        values ('30000000-0000-4000-8000-000000000001', 'uid_driver_002', 'prepared')
    $sql$,
    '23505',
    'rechaza dos cargas prepared para el mismo vehiculo'
);
select public.assert_throws(
    $sql$
        update public.loads set status = 'completed'
        where id = '80000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza prepared -> completed'
);

update public.loads set status = 'assigned'
where id = '80000000-0000-4000-8000-000000000001';
update public.loads set status = 'in_transit'
where id = '80000000-0000-4000-8000-000000000001';
update public.loads set status = 'completed'
where id = '80000000-0000-4000-8000-000000000001';

select public.assert_true(
    (select count(*) from public.load_events
     where load_id = '80000000-0000-4000-8000-000000000001') = 4,
    'registra prepared, assigned, in_transit y completed en el historial'
);

select public.assert_throws(
    $sql$
        update public.loads set status = 'pending'
        where id = '80000000-0000-4000-8000-000000000001'
    $sql$,
    '23514',
    'rechaza reactivar una carga completada'
);

-- Al completar la carga, el vehiculo y el conductor quedan libres.
insert into public.loads (id, vehicle_id, driver_id, status) values
    ('80000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'assigned');

select public.assert_true(
    (select count(*) from public.loads
     where vehicle_id = '30000000-0000-4000-8000-000000000001'
       and status in ('pending', 'prepared', 'assigned', 'in_transit')) = 1,
    'permite una nueva carga activa cuando la anterior finalizo'
);

rollback;
