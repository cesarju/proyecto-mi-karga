-- MiKarga - Pruebas B2 del cierre de entrega por conductor.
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

insert into public.users (id, name, username, email, role)
values
    ('uid_driver_b2_1', 'Conductor B2 Uno', 'b2driver1', 'b2driver1@mikarga.bo', 'driver'),
    ('uid_driver_b2_2', 'Conductor B2 Dos', 'b2driver2', 'b2driver2@mikarga.bo', 'driver');

insert into public.vehicles (id, plate, model, capacity_kg)
values
    ('84000000-0000-4000-8000-000000000001', 'B2-CONDUCTOR', 'Prueba conductor', 1000),
    ('84000000-0000-4000-8000-000000000002', 'B2-CONDUCTOR-2', 'Prueba conductor dos', 1000);

insert into public.orders
    (id, external_id, store_id, status, requested_by, approved_by, approved_at)
values
    ('84000000-0000-4000-8000-000000000011', 'ped-b2-conductor-1',
     '10000000-0000-4000-8000-000000000001', 'approved',
     'uid_store_001', 'uid_logistics_001', now()),
    ('84000000-0000-4000-8000-000000000012', 'ped-b2-conductor-2',
     '10000000-0000-4000-8000-000000000001', 'approved',
     'uid_store_001', 'uid_logistics_001', now());

insert into public.order_items (id, order_id, product_id, qty)
values
    ('84000000-0000-4000-8000-000000000021', '84000000-0000-4000-8000-000000000011',
     '20000000-0000-4000-8000-000000000001', 10),
    ('84000000-0000-4000-8000-000000000022', '84000000-0000-4000-8000-000000000012',
     '20000000-0000-4000-8000-000000000001', 10);

set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.b2_load_assign(
    array['ped-b2-conductor-1']::text[], '84000000-0000-4000-8000-000000000001',
    'uid_driver_b2_1', 'car-b2-conductor-1'
);
select public.b2_load_assign(
    array['ped-b2-conductor-2']::text[], '84000000-0000-4000-8000-000000000002',
    'uid_driver_b2_2', 'car-b2-conductor-2'
);

-- Un conductor no puede entregar un pedido que no esta en su carga.
reset role;
set local request.jwt.claims = '{"sub":"uid_driver_b2_1","role":"authenticated"}';
set local role authenticated;

select public.assert_throws(
    $sql$
        select public.b2_order_update('ped-b2-conductor-2', 'delivered', null, null, null)
    $sql$,
    '42501',
    'el conductor no entrega pedidos de otra carga'
);

-- El flujo normal del conductor cierra pedido y carga en el servidor.
select public.b2_load_status('car-b2-conductor-1', 'in_transit');
select public.b2_order_update('ped-b2-conductor-1', 'partial', null, null, null);
select public.b2_load_status('car-b2-conductor-1', 'completed');

select public.assert_true(
    (select status from public.orders where external_id = 'ped-b2-conductor-1') = 'partial',
    'el conductor registra la entrega parcial del pedido de su carga'
);
select public.assert_true(
    (select status from public.loads where external_id = 'car-b2-conductor-1') = 'completed',
    'el conductor completa su propia carga'
);
reset role;
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select status from public.vehicles where id = '84000000-0000-4000-8000-000000000001') = 'available',
    'el vehiculo queda disponible al completar la carga'
);

reset role;
rollback;
