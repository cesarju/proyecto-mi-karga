-- MiKarga - Pruebas de RLS por rol.
-- Script verificable: se ejecuta dentro de una transaccion y termina con rollback.
-- Cualquier falla lanza una excepcion y psql termina con codigo distinto de cero.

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
grant execute on function public.assert_true(boolean, text) to anon;
grant execute on function public.assert_throws(text, text, text) to anon;

-- ---------------------------------------------------------------------------
-- Fixtures (como postgres, sin RLS).
-- Se retiran las filas operativas del seed para que los conteos sean deterministas.
-- ---------------------------------------------------------------------------
delete from public.orders where external_id like 'ped-demo-%';
delete from public.loads where external_id like 'car-demo-%';

insert into public.loads (id, vehicle_id, driver_id, status) values
    ('40000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'assigned'),
    ('40000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000002',
     'uid_driver_002', 'assigned');

insert into public.load_events (load_id, status, detail) values
    ('40000000-0000-4000-8000-000000000001', 'assigned', 'carga de prueba');

insert into public.routes (id, load_id, status, version, total_km) values
    ('41000000-0000-4000-8000-000000000001', '40000000-0000-4000-8000-000000000001',
     'planned', 1, 12.5),
    ('41000000-0000-4000-8000-000000000002', '40000000-0000-4000-8000-000000000002',
     'planned', 1, 18.0);

insert into public.route_stops (id, route_id, store_id, seq, status) values
    ('42000000-0000-4000-8000-000000000001', '41000000-0000-4000-8000-000000000001',
     '10000000-0000-4000-8000-000000000001', 1, 'pending'),
    ('42000000-0000-4000-8000-000000000002', '41000000-0000-4000-8000-000000000002',
     '10000000-0000-4000-8000-000000000002', 1, 'pending'),
    ('42000000-0000-4000-8000-000000000003', '41000000-0000-4000-8000-000000000001',
     '10000000-0000-4000-8000-000000000003', 2, 'pending');

insert into public.orders (id, store_id, load_id, status, requested_by, approved_by) values
    ('50000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001',
     '40000000-0000-4000-8000-000000000001', 'approved', 'uid_store_001', 'uid_logistics_001'),
    ('50000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000002',
     '40000000-0000-4000-8000-000000000002', 'approved', 'uid_store_002', 'uid_logistics_001');

insert into public.order_items (id, order_id, product_id, qty) values
    ('60000000-0000-4000-8000-000000000001', '50000000-0000-4000-8000-000000000001',
     '20000000-0000-4000-8000-000000000001', 10),
    ('60000000-0000-4000-8000-000000000002', '50000000-0000-4000-8000-000000000001',
     '20000000-0000-4000-8000-000000000004', 5),
    ('60000000-0000-4000-8000-000000000003', '50000000-0000-4000-8000-000000000002',
     '20000000-0000-4000-8000-000000000002', 8);

insert into public.deliveries (id, route_stop_id, status) values
    ('43000000-0000-4000-8000-000000000001', '42000000-0000-4000-8000-000000000001', 'completed'),
    ('43000000-0000-4000-8000-000000000002', '42000000-0000-4000-8000-000000000002', 'completed');

insert into public.delivery_items (id, delivery_id, order_item_id, qty_delivered, qty_pending) values
    ('44000000-0000-4000-8000-000000000001', '43000000-0000-4000-8000-000000000001',
     '60000000-0000-4000-8000-000000000001', 10, 0);

-- ---------------------------------------------------------------------------
-- Admin: acceso total a usuarios, tiendas, productos y vehiculos; lectura del resto.
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_admin_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.users) = 8,
    'admin lee todos los usuarios'
);
select public.assert_true(
    (select count(*) from public.stores) = 5,
    'admin lee todas las tiendas'
);
select public.assert_true(
    (select count(*) from public.loads) = 2,
    'admin lee todas las cargas'
);
select public.assert_true(
    (select count(*) from public.orders) = 2,
    'admin lee todos los pedidos'
);
select public.assert_true(
    (select count(*) from public.audit_log) = 0,
    'admin puede leer audit_log'
);
select public.assert_true(
    (select count(*) from public.load_events) = 1,
    'admin lee el historial de cargas'
);

insert into public.products (id, name, category, unit, weight_kg) values
    ('20000000-0000-4000-8000-000000000099', 'Producto temporal', 'prueba', 'unidad', 0.100);
select public.assert_true(
    (select count(*) from public.products where id = '20000000-0000-4000-8000-000000000099') = 1,
    'admin puede insertar productos'
);

reset role;

-- ---------------------------------------------------------------------------
-- Anon: sin acceso.
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{}';
set local role anon;

select public.assert_true(
    (select count(*) from public.orders) = 0,
    'anon no ve pedidos'
);
select public.assert_true(
    (select count(*) from public.users) = 0,
    'anon no ve usuarios'
);

reset role;

-- ---------------------------------------------------------------------------
-- Logistica: CRUD de pedidos, cargas y rutas; lectura operativa.
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.orders) = 2,
    'logistica lee todos los pedidos'
);
select public.assert_true(
    (select count(*) from public.loads) = 2,
    'logistica lee todas las cargas'
);
select public.assert_true(
    (select count(*) from public.deliveries) = 2,
    'logistica lee todas las entregas'
);
select public.assert_true(
    (select count(*) from public.vehicle_positions) = 0,
    'logistica lee posiciones (inicialmente vacias)'
);

insert into public.orders (id, store_id, status, requested_by, approved_by) values
    ('50000000-0000-4000-8000-000000000010', '10000000-0000-4000-8000-000000000003',
     'approved', 'uid_store_003', 'uid_logistics_001');
select public.assert_true(
    (select count(*) from public.orders where id = '50000000-0000-4000-8000-000000000010') = 1,
    'logistica crea pedidos aprobados'
);

insert into public.route_updates (route_id, reason, new_version, calc_ms) values
    ('41000000-0000-4000-8000-000000000001', 'traffic', 2, 1200);
select public.assert_true(
    (select count(*) from public.route_updates) = 1,
    'logistica registra recalculos de ruta'
);

reset role;

-- ---------------------------------------------------------------------------
-- Conductor 1: solo sus cargas, rutas, paradas y pedidos.
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_driver_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.loads) = 1
    and (select id from public.loads) = '40000000-0000-4000-8000-000000000001',
    'conductor solo ve su carga'
);
select public.assert_true(
    (select count(*) from public.routes) = 1,
    'conductor solo ve su ruta'
);
select public.assert_true(
    (select count(*) from public.route_stops) = 2,
    'conductor ve las paradas de su ruta'
);
select public.assert_true(
    (select count(*) from public.orders) = 1,
    'conductor solo ve pedidos de su carga'
);
select public.assert_true(
    (select count(*) from public.stores) = 2,
    'conductor ve las tiendas de sus paradas'
);
select public.assert_true(
    (select count(*) from public.products) = 2,
    'conductor ve los productos de sus pedidos'
);
select public.assert_true(
    (select count(*) from public.load_events) = 1,
    'conductor ve el historial de su carga'
);

insert into public.vehicle_positions (route_id, driver_id, lat, lng, recorded_at, client_id) values
    ('41000000-0000-4000-8000-000000000001', 'uid_driver_001', -16.5085, -68.1290,
     now(), '45000000-0000-4000-8000-000000000001');
select public.assert_true(
    (select count(*) from public.vehicle_positions) = 1,
    'conductor inserta posiciones en su ruta'
);

select public.assert_throws(
    $sql$
        insert into public.vehicle_positions (route_id, driver_id, lat, lng, recorded_at, client_id)
        values ('41000000-0000-4000-8000-000000000002', 'uid_driver_001', -16.5, -68.1,
                now(), '45000000-0000-4000-8000-000000000002')
    $sql$,
    '42501',
    'conductor no inserta posiciones en ruta ajena'
);

select public.assert_true(
    (select count(*) from public.deliveries) = 1,
    'conductor solo ve entregas de su ruta'
);

insert into public.deliveries (id, route_stop_id, status) values
    ('43000000-0000-4000-8000-000000000003', '42000000-0000-4000-8000-000000000003', 'completed');
select public.assert_true(
    (select count(*) from public.deliveries) = 2,
    'conductor registra entrega en su parada'
);

select public.assert_throws(
    $sql$
        insert into public.deliveries (id, route_stop_id, status)
        values ('43000000-0000-4000-8000-000000000004',
                '42000000-0000-4000-8000-000000000002', 'completed')
    $sql$,
    '42501',
    'conductor no registra entregas en rutas ajenas'
);

insert into public.delivery_items (delivery_id, order_item_id, qty_delivered, qty_pending) values
    ('43000000-0000-4000-8000-000000000001', '60000000-0000-4000-8000-000000000002', 5, 0);
select public.assert_true(
    (select count(*) from public.delivery_items) = 2,
    'conductor registra items de su entrega'
);

select public.assert_throws(
    $sql$
        insert into public.delivery_items (delivery_id, order_item_id, qty_delivered, qty_pending)
        values ('43000000-0000-4000-8000-000000000002',
                '60000000-0000-4000-8000-000000000003', 8, 0)
    $sql$,
    '42501',
    'conductor no registra items en entregas ajenas'
);

insert into public.incidents (route_id, driver_id, type, severity, description) values
    ('41000000-0000-4000-8000-000000000001', 'uid_driver_001', 'traffic', 'high',
     'Desvio por bloqueo en Av. 6 de Agosto');
select public.assert_true(
    (select count(*) from public.incidents) = 1,
    'conductor registra incidencias en su ruta'
);

select public.assert_throws(
    $sql$
        insert into public.incidents (route_id, driver_id, type, severity, description)
        values ('41000000-0000-4000-8000-000000000002', 'uid_driver_001', 'traffic', 'low', 'x')
    $sql$,
    '42501',
    'conductor no registra incidencias en ruta ajena'
);

reset role;

-- ---------------------------------------------------------------------------
-- Tienda 1: solo sus pedidos y su tienda.
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_store_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.orders) = 1
    and (select id from public.orders) = '50000000-0000-4000-8000-000000000001',
    'tienda solo ve sus pedidos'
);
select public.assert_true(
    (select count(*) from public.order_items) = 2,
    'tienda ve los items de sus pedidos'
);
select public.assert_true(
    (select count(*) from public.stores) = 1,
    'tienda solo ve su tienda'
);
select public.assert_true(
    (select count(*) from public.deliveries) = 1,
    'tienda ve entregas de sus pedidos'
);
select public.assert_true(
    (select count(*) from public.delivery_items) = 2,
    'tienda ve items entregados de sus pedidos'
);
select public.assert_true(
    (select count(*) from public.load_events) = 0,
    'tienda no ve historial de cargas'
);

insert into public.orders (id, store_id, status, requested_by) values
    ('50000000-0000-4000-8000-000000000020', '10000000-0000-4000-8000-000000000001',
     'requested', 'uid_store_001');
select public.assert_true(
    (select count(*) from public.orders) = 2,
    'tienda crea pedidos en estado requested'
);

select public.assert_throws(
    $sql$
        insert into public.orders (id, store_id, status, requested_by)
        values ('50000000-0000-4000-8000-000000000021',
                '10000000-0000-4000-8000-000000000001', 'approved', 'uid_store_001')
    $sql$,
    '42501',
    'tienda no puede crear pedidos aprobados'
);

select public.assert_throws(
    $sql$
        insert into public.orders (id, store_id, status, requested_by)
        values ('50000000-0000-4000-8000-000000000022',
                '10000000-0000-4000-8000-000000000002', 'requested', 'uid_store_001')
    $sql$,
    '42501',
    'tienda no puede crear pedidos para otra tienda'
);

update public.orders set status = 'delivered'
where id = '50000000-0000-4000-8000-000000000001';
select public.assert_true(
    (select status from public.orders where id = '50000000-0000-4000-8000-000000000001') = 'delivered',
    'tienda confirma la recepcion de su pedido'
);

select public.assert_throws(
    $sql$
        update public.orders set status = 'approved'
        where id = '50000000-0000-4000-8000-000000000001'
    $sql$,
    '42501',
    'tienda no puede aprobar pedidos'
);

update public.orders set status = 'delivered'
where id = '50000000-0000-4000-8000-000000000002';
select public.assert_true(
    (select count(*) from public.orders where id = '50000000-0000-4000-8000-000000000002') = 0,
    'tienda no puede modificar pedidos de otra tienda'
);

reset role;

select public.assert_true(
    (select status from public.orders where id = '50000000-0000-4000-8000-000000000002') = 'approved',
    'el pedido de otra tienda conserva su estado'
);

rollback;
