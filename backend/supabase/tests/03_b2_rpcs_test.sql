-- MiKarga - Pruebas B2 de las operaciones atomicas expuestas por PostgREST.
-- Se ejecuta dentro de una transaccion y termina con rollback.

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

grant execute on function public.assert_true(boolean, text) to authenticated;
grant execute on function public.assert_throws(text, text, text) to authenticated;

-- Los datos del seed se retiran para que los conteos sean deterministas.
delete from public.orders where external_id like 'ped-demo-%';
delete from public.loads where external_id like 'car-demo-%';

-- Vehiculo de prueba con capacidad suficiente y pedidos aprobados.
insert into public.vehicles (id, plate, model, capacity_kg)
values
    ('83000000-0000-4000-8000-000000000001', 'B2-111', 'Prueba B2', 1000),
    ('83000000-0000-4000-8000-000000000002', 'B2-222', 'Prueba capacidad', 1);

insert into public.orders
    (id, external_id, store_id, status, requested_by, approved_by, approved_at)
values
    ('83000000-0000-4000-8000-000000000011', 'ped-b2-001',
     '10000000-0000-4000-8000-000000000001', 'approved',
     'uid_store_001', 'uid_logistics_001', now()),
    ('83000000-0000-4000-8000-000000000012', 'ped-b2-002',
     '10000000-0000-4000-8000-000000000001', 'approved',
     'uid_store_001', 'uid_logistics_001', now()),
    ('83000000-0000-4000-8000-000000000013', 'ped-b2-003',
     '10000000-0000-4000-8000-000000000002', 'approved',
     'uid_store_002', 'uid_logistics_001', now()),
    ('83000000-0000-4000-8000-000000000014', 'ped-b2-004',
     '10000000-0000-4000-8000-000000000002', 'approved',
     'uid_store_002', 'uid_logistics_001', now()),
    ('83000000-0000-4000-8000-000000000015', 'ped-b2-005',
     '10000000-0000-4000-8000-000000000002', 'requested',
     'uid_store_002', null, null);

insert into public.order_items (id, order_id, product_id, qty)
values
    ('83000000-0000-4000-8000-000000000021', '83000000-0000-4000-8000-000000000011',
     '20000000-0000-4000-8000-000000000001', 10),
    ('83000000-0000-4000-8000-000000000022', '83000000-0000-4000-8000-000000000012',
     '20000000-0000-4000-8000-000000000001', 10),
    ('83000000-0000-4000-8000-000000000023', '83000000-0000-4000-8000-000000000013',
     '20000000-0000-4000-8000-000000000001', 10),
    ('83000000-0000-4000-8000-000000000014', '83000000-0000-4000-8000-000000000014',
     '20000000-0000-4000-8000-000000000001', 10);

set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

-- ---------------------------------------------------------------------------
-- Capacidad excedida: la transaccion no deja carga ni pedidos asociados.
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        select public.b2_load_assign(
            array['ped-b2-001']::text[], '83000000-0000-4000-8000-000000000002',
            'uid_driver_003', 'car-b2-capacidad'
        )
    $sql$,
    '23514',
    'b2_load_assign rechaza una carga que excede la capacidad'
);

select public.assert_true(
    (select count(*) from public.loads where external_id = 'car-b2-capacidad') = 0,
    'la carga rechazada por capacidad no queda registrada'
);

-- ---------------------------------------------------------------------------
-- Completitud: pedidos no aprobados o sin items no pueden entrar en una carga.
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        select public.b2_load_assign(
            array['ped-b2-005']::text[], '83000000-0000-4000-8000-000000000001',
            'uid_driver_003', 'car-b2-incompleta'
        )
    $sql$,
    '23514',
    'b2_load_assign rechaza pedidos que aun no estan aprobados'
);

-- ---------------------------------------------------------------------------
-- Asignacion correcta: estado asignado, historial, pedidos y vehiculo cambian.
-- ---------------------------------------------------------------------------
select public.b2_load_assign(
    array['ped-b2-001']::text[], '83000000-0000-4000-8000-000000000001',
    'uid_driver_001', 'car-b2-001'
);

select public.assert_true(
    (select status from public.loads where external_id = 'car-b2-001') = 'assigned',
    'la carga queda asignada en una sola transaccion'
);
select public.assert_true(
    (select count(*) from public.load_events
     where load_id = (select id from public.loads where external_id = 'car-b2-001')) = 2,
    'el historial registra prepared y assigned'
);
select public.assert_true(
    (select count(*) from public.orders where load_id = (select id from public.loads where external_id = 'car-b2-001')) = 1,
    'los pedidos quedan asociados a la carga'
);
select public.assert_true(
    (select status from public.vehicles where id = '83000000-0000-4000-8000-000000000001') = 'assigned',
    'el vehiculo pasa a assigned con la carga'
);

-- ---------------------------------------------------------------------------
-- Doble asignacion: mismo vehiculo o mismo conductor con carga activa.
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        select public.b2_load_assign(
            array['ped-b2-002']::text[], '83000000-0000-4000-8000-000000000001',
            'uid_driver_002', 'car-b2-vehiculo-duplicado'
        )
    $sql$,
    '23505',
    'b2_load_assign rechaza dos cargas activas para el mismo vehiculo'
);

select public.assert_throws(
    $sql$
        select public.b2_load_assign(
            array['ped-b2-002']::text[], '30000000-0000-4000-8000-000000000002',
            'uid_driver_001', 'car-b2-conductor-duplicado'
        )
    $sql$,
    '23505',
    'b2_load_assign rechaza dos cargas activas para el mismo conductor'
);

-- Segunda carga valida para otro conductor; sirve para probar RLS de conductor.
select public.b2_load_assign(
    array['ped-b2-003']::text[], '30000000-0000-4000-8000-000000000002',
    'uid_driver_002', 'car-b2-002'
);

-- ---------------------------------------------------------------------------
-- Aprobacion de pedidos: la tienda no puede aprobar su propio pedido.
-- ---------------------------------------------------------------------------
reset role;
set local request.jwt.claims = '{"sub":"uid_store_002","role":"authenticated"}';
set local role authenticated;

select public.assert_throws(
    $sql$
        select public.b2_order_update('ped-b2-005', 'approved', null, null, null)
    $sql$,
    '42501',
    'la tienda no puede aprobar su propio pedido mediante RPC'
);

reset role;
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.b2_order_update('ped-b2-005', 'approved', null, null, null);
select public.assert_true(
    (select status from public.orders where external_id = 'ped-b2-005') = 'approved',
    'logistica aprueba el pedido mediante RPC'
);

select public.assert_throws(
    $sql$
        select public.b2_order_update('ped-b2-005', 'approved', null, null, null)
    $sql$,
    '23514',
    'b2_order_update rechaza aprobar dos veces el mismo pedido'
);

-- ---------------------------------------------------------------------------
-- Transiciones de carga: el conductor solo puede iniciar su propia carga.
-- ---------------------------------------------------------------------------
reset role;
set local request.jwt.claims = '{"sub":"uid_driver_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.loads) = 1
    and (select external_id from public.loads) = 'car-b2-001',
    'el conductor solo ve su carga con RLS'
);
select public.assert_true(
    (select count(*) from public.loads where external_id = 'car-b2-002') = 0,
    'el conductor no ve la carga de otro conductor'
);

select public.assert_throws(
    $sql$
        select public.b2_load_status('car-b2-002', 'in_transit')
    $sql$,
    '42501',
    'el conductor no puede iniciar la carga de otro conductor'
);

select public.b2_load_status('car-b2-001', 'in_transit');
select public.assert_true(
    (select status from public.loads where external_id = 'car-b2-001') = 'in_transit',
    'el conductor inicia su carga asignada'
);

reset role;
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.assert_throws(
    $sql$
        select public.b2_load_status('car-b2-001', 'prepared')
    $sql$,
    '23514',
    'b2_load_status valida la maquina de estados'
);

select public.b2_load_status('car-b2-001', 'completed');
select public.assert_true(
    (select status from public.vehicles where id = '83000000-0000-4000-8000-000000000001') = 'available',
    'al completar la carga el vehiculo queda disponible'
);

select public.assert_throws(
    $sql$
        select public.b2_vehicle_status(
            '83000000-0000-4000-8000-000000000001', 'out_of_service'
        )
    $sql$,
    '42501',
    'logistica no cambia directamente el estado del vehiculo'
);

reset role;
rollback;
